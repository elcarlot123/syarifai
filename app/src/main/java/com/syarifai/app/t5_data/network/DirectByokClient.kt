package com.syarifai.app.t5_data.network

import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.MessageRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Client-Direct BYOK: koneksi langsung dari Android ke provider AI tanpa proxy Cloudflare Worker.
 */
class DirectByokClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendChatCompletion(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        maxTokens: Int,
        history: List<ChatMessage>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val endpoint = "$cleanBase/chat/completions"

            val messagesArray = JSONArray().apply {
                history.forEach { msg ->
                    val roleStr = when (msg.role) {
                        MessageRole.USER -> "user"
                        MessageRole.ASSISTANT -> "assistant"
                        MessageRole.SYSTEM -> "system"
                    }
                    put(JSONObject().apply {
                        put("role", roleStr)
                        put("content", msg.content)
                    })
                }
            }

            val payload = JSONObject().apply {
                put("model", modelId)
                put("max_tokens", maxTokens)
                put("messages", messagesArray)
            }.toString()

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Provider error (${response.code}): $raw")
                }
                val root = JSONObject(raw)
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
                    .ifEmpty { error("Respons model kosong.") }
            }
        }
    }
}