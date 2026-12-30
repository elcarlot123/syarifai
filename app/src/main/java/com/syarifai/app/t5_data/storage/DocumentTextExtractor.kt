package com.syarifai.app.t5_data.storage

import android.content.Context
import android.net.Uri
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

sealed interface DocumentExtractResult {
    data class Success(
        val text: String,
        val truncated: Boolean = false
    ) : DocumentExtractResult

    data class Failure(
        val reason: String
    ) : DocumentExtractResult
}

object DocumentTextExtractor {

    const val DEFAULT_MAX_CHARS = 12_000
    private const val MAX_FILE_BYTES = 10 * 1024 * 1024 // 10 MB

    suspend fun extractFromUri(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String,
        maxChars: Int = DEFAULT_MAX_CHARS
    ): DocumentExtractResult = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext DocumentExtractResult.Failure(
                    "Tidak dapat membuka file '$fileName'."
                )
            stream.use { input ->
                val bytes = readBytesLimited(input, MAX_FILE_BYTES)
                    ?: return@withContext DocumentExtractResult.Failure(
                        "Ukuran file '$fileName' melebihi batas 10 MB."
                    )
                extractFromBytes(bytes, mimeType, fileName, maxChars)
            }
        }.getOrElse { err ->
            DocumentExtractResult.Failure(
                "Gagal membaca dokumen '$fileName': ${err.message ?: "error tidak diketahui"}"
            )
        }
    }

    fun extractFromBytes(
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        maxChars: Int = DEFAULT_MAX_CHARS
    ): DocumentExtractResult {
        if (bytes.isEmpty()) {
            return DocumentExtractResult.Failure("Dokumen '$fileName' kosong.")
        }

        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.lowercase()

        val rawResult = when {
            lowerMime.contains("wordprocessingml") || lowerName.endsWith(".docx") ->
                extractDocx(bytes, fileName)

            lowerMime == "application/pdf" || lowerName.endsWith(".pdf") ->
                extractPdf(bytes, fileName)

            lowerMime.startsWith("text/") ||
                lowerName.endsWith(".txt") ||
                lowerName.endsWith(".md") ||
                lowerName.endsWith(".csv") ||
                lowerName.endsWith(".json") ->
                extractPlainText(bytes, fileName)

            else ->
                DocumentExtractResult.Failure(
                    "Format dokumen '$fileName' ($mimeType) belum didukung untuk ekstraksi teks."
                )
        }

        return when (rawResult) {
            is DocumentExtractResult.Failure -> rawResult
            is DocumentExtractResult.Success -> {
                val cleaned = rawResult.text.trim()
                if (cleaned.isEmpty()) {
                    DocumentExtractResult.Failure(
                        "Tidak ada teks yang dapat diekstrak dari '$fileName'."
                    )
                } else if (cleaned.length > maxChars) {
                    DocumentExtractResult.Success(
                        text = cleaned.take(maxChars) +
                            "\n\n[Catatan: Teks dipotong pada $maxChars karakter karena melebihi batas konteks.]",
                        truncated = true
                    )
                } else {
                    DocumentExtractResult.Success(text = cleaned, truncated = false)
                }
            }
        }
    }

    private fun extractPlainText(bytes: ByteArray, fileName: String): DocumentExtractResult {
        return runCatching {
            val content = String(bytes, StandardCharsets.UTF_8)
            DocumentExtractResult.Success(content)
        }.getOrElse {
            DocumentExtractResult.Failure("Gagal mendekode teks UTF-8 pada '$fileName'.")
        }
    }

    private fun extractDocx(bytes: ByteArray, fileName: String): DocumentExtractResult {
        return runCatching {
            var documentXmlBytes: ByteArray? = null
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        documentXmlBytes = zis.readBytes()
                        break
                    }
                    entry = zis.nextEntry
                }
            }

            val xmlBytes = documentXmlBytes
                ?: return DocumentExtractResult.Failure(
                    "Struktur DOCX '$fileName' tidak valid (word/document.xml tidak ditemukan)."
                )

            val parsed = parseDocxXml(xmlBytes)
            DocumentExtractResult.Success(parsed)
        }.getOrElse { err ->
            DocumentExtractResult.Failure(
                "Gagal mengekstrak DOCX '$fileName': ${err.message ?: "file rusak"}"
            )
        }
    }

    private fun parseDocxXml(xmlBytes: ByteArray): String {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setExpandEntityReferences(false)
        }
        val document = factory.newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlBytes))
        val paragraphs = document.getElementsByTagNameNS("*", "p")
        val sb = StringBuilder()

        for (i in 0 until paragraphs.length) {
            val paragraph = paragraphs.item(i)
            val textNodes = paragraph.childNodes
            appendDocxTextNodes(paragraph, sb)
            if (i < paragraphs.length - 1) sb.append('\\n')
        }
        return sb.toString()
    }

    private fun appendDocxTextNodes(node: org.w3c.dom.Node, out: StringBuilder) {
        if (node.nodeType == org.w3c.dom.Node.ELEMENT_NODE) {
            when (node.localName ?: node.nodeName.substringAfter(':')) {
                "t" -> out.append(node.textContent.orEmpty())
                "tab" -> out.append('\\t')
                "br" -> out.append('\\n')
                else -> {
                    val children = node.childNodes
                    for (i in 0 until children.length) {
                        appendDocxTextNodes(children.item(i), out)
                    }
                }
            }
        }
    }

    private fun extractPdf(bytes: ByteArray, fileName: String): DocumentExtractResult {
        val header = String(bytes.take(8).toByteArray(), StandardCharsets.ISO_8859_1)
        if (!header.startsWith("%PDF-")) {
            return DocumentExtractResult.Failure("File '$fileName' bukan dokumen PDF yang valid.")
        }

        val rawLatin = String(bytes, StandardCharsets.ISO_8859_1)
        val extracted = StringBuilder()

        appendPdfTextOperators(rawLatin, extracted)

        var searchIndex = 0
        while (searchIndex < rawLatin.length) {
            val streamStart = rawLatin.indexOf("stream", searchIndex)
            if (streamStart == -1) break
            var dataStart = streamStart + 6
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\r') dataStart++
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\n') dataStart++

            val streamEnd = rawLatin.indexOf("endstream", dataStart)
            if (streamEnd == -1) break

            val slice = bytes.copyOfRange(dataStart, streamEnd)
            val inflated = runCatching {
                InflaterInputStream(ByteArrayInputStream(slice)).use { it.readBytes() }
            }.getOrNull()

            if (inflated != null && inflated.isNotEmpty()) {
                appendPdfTextOperators(String(inflated, StandardCharsets.ISO_8859_1), extracted)
            }
            searchIndex = streamEnd + 9
        }

        val result = extracted.toString().replace(Regex("[ \\t]+"), " ").trim()
        return if (result.isEmpty()) {
            DocumentExtractResult.Failure(
                "PDF '$fileName' tidak memiliki lapisan teks yang dapat diekstrak " +
                    "(kemungkinan berupa hasil scan/gambar atau terenkripsi)."
            )
        } else {
            DocumentExtractResult.Success(result)
        }
    }

    private fun appendPdfTextOperators(content: String, out: StringBuilder) {
        val btEtRegex = Regex("""BT\s(.*?)\sET""", setOf(RegexOption.DOT_MATCHES_ALL))
        val literalRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)""")

        btEtRegex.findAll(content).forEach { block ->
            val blockText = block.groupValues[1]
            literalRegex.findAll(blockText).forEach { lit ->
                val unescaped = lit.groupValues[1]
                    .replace("""\(""", "(") .replace("""\)""", ")")
                    .replace("""\\""", "\\")
                if (unescaped.isNotBlank()) {
                    out.append(unescaped).append(' ')
                }
            }
            out.append('\n')
        }
    }

    private fun readBytesLimited(input: InputStream, limit: Int): ByteArray? {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read == -1) break
            total += read
            if (total > limit) return null
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }
}
