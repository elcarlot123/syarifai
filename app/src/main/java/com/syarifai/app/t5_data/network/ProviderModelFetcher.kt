package com.syarifai.app.t5_data.network

import com.syarifai.app.t4_domain.model.ProviderModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Fetch daftar model dinamis langsung dari provider API key user (Client-Direct BYOK).
 */
class ProviderModelFetcher(
    private val client: OkHttpClient = OkHttpClient()
) {
    suspend fun fetchModels(
        baseUrl: String,
        apiKey: String
    ): Result<List<ProviderModelInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val endpoint = "$cleanBase/models"
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Gagal mengambil model (${response.code}): $raw")
                }
                val data = JSONObject(raw).optJSONArray("data") ?: return@use emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        if (id.isNotEmpty()) {
                            add(ProviderModelInfo(id = id, displayName = id))
                        }
                    }
                }.sortedBy { it.id }
            }
        }
    }
}