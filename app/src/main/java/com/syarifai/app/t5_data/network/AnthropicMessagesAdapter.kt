package com.syarifai.app.t5_data.network

import android.content.ContentResolver
import android.net.Uri
import android.util.Base64
import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.MessageRole
import com.syarifai.app.t4_domain.model.ModelCapabilities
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
 * Anthropic Messages API adapter. Requests are sent directly from the Android
 * client using the seller's BYOK key; no Cloudflare Worker proxy is involved.
 */
class AnthropicMessagesAdapter(
    private val contentResolver: ContentResolver,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build(),
    private val maxImageBytes: Long = 10L * 1024L * 1024L
) : ProviderAdapter {
    override val id: String = "anthropic-messages"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun messagesEndpoint(baseUrl: String): String {
        val parsed = baseUrl.trim().trimEnd('/').toHttpUrlOrNull()
            ?: throw ChatRequestFailure.InvalidProviderUrl()
        if (parsed.scheme != "https") throw ChatRequestFailure.InvalidProviderUrl()
        val root = parsed.toString().trimEnd('/')
        return if (root.endsWith("/v1")) "$root/messages" else "$root/v1/messages"
    }

    override suspend fun fetchModels(config: ProviderConfig): Result<List<ProviderModelInfo>> =
        Result.failure(
            ChatRequestFailure.PayloadRejected(
                "Anthropic Messages API tidak menyediakan endpoint daftar model; masukkan model ID secara manual."
            )
        )

    override suspend fun send(
        config: ProviderConfig,
        history: List<ChatMessage>,
        capabilities: ModelCapabilities
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!capabilities.supportsText) {
                throw ChatRequestFailure.UnsupportedCapability("teks")
            }

            val systemPrompt = history
                .filter { it.role == MessageRole.SYSTEM }
                .map { it.content }
                .filter { it.isNotBlank() }
                .joinToString("\n\n")

            val messages = JSONArray()
            history.filter { it.role != MessageRole.SYSTEM }.forEach { message ->
                val imageAttachments = message.attachments.filter {
                    it.mimeType.lowercase().startsWith("image/")
                }
                if (imageAttachments.isNotEmpty() && !capabilities.supportsImages) {
                    throw ChatRequestFailure.UnsupportedCapability("gambar/vision")
                }

                val content = JSONArray()
                if (message.content.isNotBlank()) {
                    content.put(JSONObject().apply {
                        put("type", "text")
                        put("text", message.content)
                    })
                }

                imageAttachments.forEach { attachment ->
                    val bytes = contentResolver
                        .openInputStream(Uri.parse(attachment.uriString))
                        ?.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > maxImageBytes) {
                                    throw ChatRequestFailure.PayloadRejected(
                                        "Gambar melewati batas 10 MiB."
                                    )
                                }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        } ?: throw ChatRequestFailure.AttachmentUnavailable(attachment.name)

                    content.put(JSONObject().apply {
                        put("type", "image")
                        put("source", JSONObject().apply {
                            put("type", "base64")
                            put("media_type", attachment.mimeType)
                            put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        })
                    })
                }

                if (content.length() == 0) {
                    content.put(JSONObject().put("type", "text").put("text", ""))
                }
                messages.put(JSONObject().apply {
                    put(
                        "role",
                        if (message.role == MessageRole.ASSISTANT) "assistant" else "user"
                    )
                    put("content", content)
                })
            }

            val payload = JSONObject().apply {
                if (systemPrompt.isNotBlank()) put("system", systemPrompt)
                put("model", config.modelId)
                put("max_tokens", config.maxTokens.coerceIn(1, 32768))
                put("messages", messages)
            }.toString()

            val request = Request.Builder()
                .url(messagesEndpoint(config.baseUrl))
                .header("x-api-key", config.apiKey.trim())
                .header("anthropic-version", "2023-06-01")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw ChatRequestFailure.PayloadRejected(
                        "Anthropic menolak request (${response.code})."
                    )
                }
                JSONObject(raw).optJSONArray("content")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    .orEmpty()
                    .ifEmpty {
                        throw ChatRequestFailure.PayloadRejected("Respons Anthropic kosong.")
                    }
            }
        }
    }
}
