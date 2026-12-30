package com.syarifai.app.t5_data.network

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.ModelCapabilities
import com.syarifai.app.t4_domain.model.MessageRole
import com.syarifai.app.t4_domain.model.ProviderModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Adapter untuk provider yang telah diverifikasi kompatibel dengan format
 * OpenAI Chat Completions dan image_url data URL. Provider lain wajib adapter sendiri.
 */
class OpenAiCompatibleAdapter(
    private val contentResolver: ContentResolver,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build(),
    private val maxImageBytes: Long = 10L * 1024L * 1024L
) : ProviderAdapter {
    override val id: String = "openai-compatible"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun endpoint(baseUrl: String, path: String): String {
        val url = baseUrl.trim().trimEnd('/')
        val parsed = url.toHttpUrlOrNull()
            ?: throw ChatRequestFailure.InvalidProviderUrl()
        if (parsed.scheme != "https") throw ChatRequestFailure.InvalidProviderUrl()
        return "$url/$path"
    }

    override suspend fun fetchModels(config: ProviderConfig): Result<List<ProviderModelInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(endpoint(config.baseUrl, "models"))
                    .header("Authorization", "Bearer ${config.apiKey.trim()}")
                    .get().build()
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw ChatRequestFailure.PayloadRejected(
                        "Provider models error (${response.code})."
                    )
                    val data = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until data.length()) {
                            val id = data.optJSONObject(i)?.optString("id").orEmpty().trim()
                            if (id.isNotEmpty()) add(ProviderModelInfo(id, id))
                        }
                    }.sortedBy { it.id }
                }
            }
        }

    override suspend fun send(
        config: ProviderConfig,
        history: List<ChatMessage>,
        capabilities: ModelCapabilities
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!capabilities.supportsText) throw ChatRequestFailure.UnsupportedCapability("teks")
            val messages = JSONArray()
            history.forEach { msg ->
                val role = when (msg.role) {
                    MessageRole.USER -> "user"
                    MessageRole.ASSISTANT -> "assistant"
                    MessageRole.SYSTEM -> "system"
                }
                val imageAttachments = msg.attachments.filter {
                    it.mimeType.lowercase().startsWith("image/")
                }
                val unsupportedAttachments = msg.attachments.filterNot {
                    it.mimeType.lowercase().startsWith("image/")
                }
                if (unsupportedAttachments.isNotEmpty()) {
                    throw ChatRequestFailure.PayloadRejected(
                        "Dokumen/audio belum memiliki extractor dan adapter payload aktif: ${unsupportedAttachments.first().name}"
                    )
                }
                if (imageAttachments.isNotEmpty() && !capabilities.supportsImages) {
                    throw ChatRequestFailure.UnsupportedCapability("gambar/vision")
                }
                val content = if (imageAttachments.isEmpty()) {
                    msg.content
                } else {
                    JSONArray().apply {
                        if (msg.content.isNotBlank()) put(JSONObject().apply {
                            put("type", "text")
                            put("text", msg.content)
                        })
                        imageAttachments.forEach { attachment ->
                            val uri = Uri.parse(attachment.uriString)
                            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                                val output = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > maxImageBytes) {
                                        throw ChatRequestFailure.PayloadRejected("Gambar melewati batas 10 MiB.")
                                    }
                                    output.write(buffer, 0, count)
                                }
                                output.toByteArray()
                            } ?: throw ChatRequestFailure.AttachmentUnavailable(attachment.name)
                            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().put(
                                    "url", "data:${attachment.mimeType};base64,$encoded"
                                ))
                            })
                        }
                    }
                }
                messages.put(JSONObject().apply {
                    put("role", role)
                    put("content", content)
                })
            }

            val payload = JSONObject().apply {
                put("model", config.modelId)
                put("max_tokens", config.maxTokens.coerceIn(1, 32768))
                put("messages", messages)
            }.toString()
            val request = Request.Builder()
                .url(endpoint(config.baseUrl, "chat/completions"))
                .header("Authorization", "Bearer ${config.apiKey.trim()}")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw ChatRequestFailure.PayloadRejected("Provider menolak request (${response.code}).")
                }
                JSONObject(raw).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")
                    ?.optString("content")?.trim()
                    .orEmpty().ifEmpty { throw ChatRequestFailure.PayloadRejected("Respons model kosong.") }
            }
        }
    }
}
