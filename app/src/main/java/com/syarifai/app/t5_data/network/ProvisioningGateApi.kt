package com.syarifai.app.t5_data.network
import com.syarifai.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
data class HmacVerifyResponse(val ok:Boolean,val sellerPrefix:String="",val sessionToken:String="",val expiresAtMs:Long=0L,val error:String="")
data class AdminApiResponse(val ok:Boolean,val error:String="")
data class RedeemApiResponse(val ok:Boolean,val sellerPrefix:String="",val durationDaysAdded:Int=0,val tokenQuotaAdded:Int=0,val newExpiresAtMs:Long=0L,val error:String="")
class ProvisioningGateApi(private val baseUrl:String=BuildConfig.PROVISIONING_BASE_URL,private val client:OkHttpClient=OkHttpClient()){
 private val json="application/json; charset=utf-8".toMediaType()
 suspend fun verifyAdminHmac(challenge:String,nonce:String,signature:String,adminLabel:String="Admin"):HmacVerifyResponse=withContext(Dispatchers.IO){runCatching{val body=JSONObject().apply{put("challenge",challenge);put("nonce",nonce);put("signature",signature);put("adminLabel",adminLabel)}.toString();val req=Request.Builder().url("$baseUrl/admin/verify-hmac").header("X-HMAC-Timestamp",(System.currentTimeMillis()/1000L).toString()).post(body.toRequestBody(json)).build();client.newCall(req).execute().use{r->val b=JSONObject(r.body?.string().orEmpty());if(r.isSuccessful&&b.optBoolean("ok"))HmacVerifyResponse(true,b.optString("sellerPrefix"),b.optString("sessionToken"),b.optLong("expiresAt"))else HmacVerifyResponse(false,error=b.optString("error","Verifikasi gagal"))}}.getOrElse{HmacVerifyResponse(false,error=it.message?:"Koneksi gagal")}}
 suspend fun generateVoucher(token:String,prefix:String,packageId:String,username:String,deviceId:String):AdminApiResponse=adminPost("/admin/vouchers/generate",token,JSONObject().apply{put("sellerPrefix",prefix);put("packageId",packageId);put("boundUsername",username);put("boundDeviceId",deviceId)}.toString())
 suspend fun logoutAdmin(token:String):AdminApiResponse=adminPost("/admin/logout",token,"{}")
 private suspend fun adminPost(path:String,token:String,payload:String):AdminApiResponse=withContext(Dispatchers.IO){if(token.isBlank())return@withContext AdminApiResponse(false,"Sesi admin tidak tersedia. Verifikasi HMAC kembali.");runCatching{val req=Request.Builder().url("$baseUrl$path").header("Authorization","Bearer $token").post(payload.toRequestBody(json)).build();client.newCall(req).execute().use{r->val b=JSONObject(r.body?.string().orEmpty());when{r.code==401->AdminApiResponse(false,"Sesi admin tidak valid/kedaluwarsa. Verifikasi HMAC kembali.");r.code==403->AdminApiResponse(false,b.optString("error","Akses admin ditolak (403)."));r.isSuccessful&&b.optBoolean("ok")->AdminApiResponse(true);else->AdminApiResponse(false,b.optString("error","Permintaan admin gagal (HTTP "+r.code+")."))}}}.getOrElse{AdminApiResponse(false,it.message?:"Koneksi gagal")}}
 suspend fun redeemVoucher(code:String,username:String,deviceId:String,currentExpiresAtMs:Long):RedeemApiResponse=withContext(Dispatchers.IO){runCatching{val payload=JSONObject().apply{put("code",code.trim().uppercase());put("username",username.trim());put("deviceId",deviceId.trim());put("currentExpiresAtMs",currentExpiresAtMs)}.toString();val req=Request.Builder().url("$baseUrl/vouchers/redeem").post(payload.toRequestBody(json)).build();client.newCall(req).execute().use{r->val b=JSONObject(r.body?.string().orEmpty());if(r.isSuccessful&&b.optBoolean("ok"))RedeemApiResponse(true,b.optString("sellerPrefix"),b.optInt("durationDaysAdded"),b.optInt("tokenQuotaAdded"),b.optLong("newExpiresAt"))else RedeemApiResponse(false,error=b.optString("error","Aktivasi voucher gagal"))}}.getOrElse{RedeemApiResponse(false,error=it.message?:"Koneksi gagal")}}
}
