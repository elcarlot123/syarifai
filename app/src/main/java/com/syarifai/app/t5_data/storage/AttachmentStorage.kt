package com.syarifai.app.t5_data.storage

import android.content.Context
import android.net.Uri
import com.syarifai.app.t4_domain.model.ChatAttachment
import java.io.File
import java.util.UUID

class AttachmentStorage(
    private val context: Context,
    private val maxBytes: Long = 10L * 1024L * 1024L
) {
    private val root = File(context.filesDir, "chat_attachments").apply { mkdirs() }

    fun import(uri: Uri, displayName: String): ChatAttachment {
        val mime = context.contentResolver.getType(uri)?.lowercase()
            ?: throw IllegalArgumentException("Tipe file tidak diketahui.")
        require(mime.startsWith("image/") || mime == "application/pdf" ||
            mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            mime == "text/plain") { "Tipe file tidak didukung: $mime" }

        val id = UUID.randomUUID().toString()
        val extension = displayName.substringAfterLast('.', "").take(10)
            .filter { it.isLetterOrDigit() }.ifBlank { "bin" }
        val destination = File(root, "$id.$extension")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= maxBytes) { "File melebihi batas 10 MiB." }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IllegalArgumentException("URI lampiran tidak dapat dibaca.")
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
        return ChatAttachment(
            id = id,
            name = displayName,
            mimeType = mime,
            uriString = Uri.fromFile(destination).toString(),
            sizeBytes = destination.length()
        )
    }

    fun remove(attachment: ChatAttachment) {
        runCatching { File(Uri.parse(attachment.uriString).path.orEmpty()).delete() }
    }

    fun cleanupOrphans(referencedUris: Set<String>) {
        root.listFiles()?.forEach { file ->
            val uri = Uri.fromFile(file).toString()
            if (uri !in referencedUris) file.delete()
        }
    }
}
