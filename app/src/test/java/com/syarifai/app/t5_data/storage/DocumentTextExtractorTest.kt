package com.syarifai.app.t5_data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentTextExtractorTest {

    @Test
    fun extractPlainText_returnsContent() {
        val bytes = "Halo Syarif Ai".toByteArray(StandardCharsets.UTF_8)
        val result = DocumentTextExtractor.extractFromBytes(
            bytes = bytes,
            mimeType = "text/plain",
            fileName = "catatan.txt"
        )
        assertTrue(result is DocumentExtractResult.Success)
        val success = result as DocumentExtractResult.Success
        assertEquals("Halo Syarif Ai", success.text)
        assertFalse(success.truncated)
    }

    @Test
    fun extractPlainText_truncatesWhenExceedingLimit() {
        val bytes = "A".repeat(100).toByteArray(StandardCharsets.UTF_8)
        val result = DocumentTextExtractor.extractFromBytes(
            bytes = bytes,
            mimeType = "text/plain",
            fileName = "panjang.txt",
            maxChars = 20
        )
        assertTrue(result is DocumentExtractResult.Success)
        val success = result as DocumentExtractResult.Success
        assertTrue(success.truncated)
        assertTrue(success.text.contains("dipotong pada 20 karakter"))
    }

    @Test
    fun extractDocx_parsesDocumentXml() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Baris Pertama</w:t></w:r></w:p>
                <w:p><w:r><w:t>Baris Kedua</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write(xml.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }

        val result = DocumentTextExtractor.extractFromBytes(
            bytes = baos.toByteArray(),
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            fileName = "contoh.docx"
        )
        assertTrue(result is DocumentExtractResult.Success)
        val text = (result as DocumentExtractResult.Success).text
        assertTrue(text.contains("Baris Pertama"))
        assertTrue(text.contains("Baris Kedua"))
    }

    @Test
    fun extractEmptyFile_returnsFailure() {
        val result = DocumentTextExtractor.extractFromBytes(
            bytes = ByteArray(0),
            mimeType = "text/plain",
            fileName = "kosong.txt"
        )
        assertTrue(result is DocumentExtractResult.Failure)
    }

    @Test
    fun extractInvalidPdf_returnsExplicitFailure() {
        val result = DocumentTextExtractor.extractFromBytes(
            bytes = "bukan pdf".toByteArray(StandardCharsets.UTF_8),
            mimeType = "application/pdf",
            fileName = "rusak.pdf"
        )
        assertTrue(result is DocumentExtractResult.Failure)
    }
}
