package com.syarifai.app.t5_data.network

import com.syarifai.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class HmacVerifyResponse(
    val ok: Boolean,
    val sellerPrefix: String = "",
    val error: String = ""
)

data class RedeemApiResponse(
    val ok: Boolean,
    val sellerPrefix: String = "",
    val durationDaysAdded: Int = 0,
    val tokenQuotaAdded: Int = 0,
    val newExpiresAtMs: Long = 0L,
    val error: String = ""
)

class ProvisioningGateApi(
    private val baseUrl: String = BuildConfig.PROVISIONING_BASE_URL,
    private val client: OkHttpClient = OkHttpClient()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyAdminHmac(
        challenge: String,
        nonce: String,
        signature: String,
        adminLabel: String = "Admin"
    ): HmacVerifyResponse = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("challenge", challenge)
                put("nonce", nonce)
                put("signature", signature)
                put("adminLabel", adminLabel)
            }.toString()

            val timestamp = (System.currentTimeMillis() / 1000L).toString()
            val request = Request.Builder()
                .url("$baseUrl/admin/verify-hmac")
                .header("X-HMAC-Timestamp", timestamp)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = JSONObject(response.body?.string().orEmpty())
                if (response.isSuccessful && body.optBoolean("ok")) {
                    HmacVerifyResponse(
                        ok = true,
                        sellerPrefix = body.optString("sellerPrefix")
                    )
                } else {
                    HmacVerifyResponse(
                        ok = false,
                        error = body.optString("error", "Verifikasi gagal")
                    )
                }
            }
        }.getOrElse {
            HmacVerifyResponse(ok = false, error = it.message ?: "Koneksi gagal")
        }
    }

    suspend fun redeemVoucher(
        code: String,
        username: String,
        deviceId: String,
        currentExpiresAtMs: Long
    ): RedeemApiResponse = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("code", code.trim().uppercase())
                put("username", username.trim())
                put("deviceId", deviceId.trim())
                put("currentExpiresAtMs", currentExpiresAtMs)
            }.toString()

            val request = Request.Builder()
                .url("$baseUrl/vouchers/redeem")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = JSONObject(response.body?.string().orEmpty())
                if (response.isSuccessful && body.optBoolean("ok")) {
                    RedeemApiResponse(
                        ok = true,
                        sellerPrefix = body.optString("sellerPrefix"),
                        durationDaysAdded = body.optInt("durationDaysAdded"),
                        tokenQuotaAdded = body.optInt("tokenQuotaAdded"),
                        newExpiresAtMs = body.optLong("newExpiresAt")
                    )
                } else {
                    RedeemApiResponse(
                        ok = false,
                        error = body.optString("error", "Aktivasi voucher gagal")
                    )
                }
            }
        }.getOrElse {
            RedeemApiResponse(ok = false, error = it.message ?: "Koneksi gagal")
        }
    }
}