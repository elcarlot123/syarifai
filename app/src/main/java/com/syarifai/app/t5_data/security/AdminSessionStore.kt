package com.syarifai.app.t5_data.security
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
private val Context.adminSessionDataStore by preferencesDataStore(name="syarif_admin_session")
enum class ProviderFormat { OPENAI_COMPATIBLE, ANTHROPIC_MESSAGES }
data class AdminSessionState(val isUnlocked:Boolean=false,val expiresAtMs:Long=0L,val sellerPrefix:String="",val hmacVerified:Boolean=false,val sessionToken:String="",val baseUrl:String="https://api.openai.com/v1",val apiKey:String="",val tokenLimit:Int=4096,val providerFormat:ProviderFormat=ProviderFormat.OPENAI_COMPATIBLE,val supportsImages:Boolean=false,val supportsDocuments:Boolean=false)
private class KeystoreSecretStore(context:Context) {
 private val prefs=context.getSharedPreferences("syarif_admin_secrets",Context.MODE_PRIVATE)
 private val alias="syarif_admin_api_key_v1"
 private fun key():SecretKey { val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}; (ks.getKey(alias,null) as? SecretKey)?.let{return it}; val gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore"); gen.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build()); return gen.generateKey() }
 fun put(name:String,value:String){if(value.isBlank()){prefs.edit().remove("${name}_ciphertext").apply();return};val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());val data=c.doFinal(value.toByteArray(Charsets.UTF_8));prefs.edit().putString("${name}_ciphertext",Base64.encodeToString(c.iv+data,Base64.NO_WRAP)).apply()}
 fun get(name:String):String {val packed=prefs.getString("${name}_ciphertext",null)?:return "";return runCatching{val b=Base64.decode(packed,Base64.NO_WRAP);require(b.size>12);val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12)));String(c.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8)}.getOrDefault("")}
}
class AdminSessionStore(private val context:Context){
 private val secrets=KeystoreSecretStore(context)
 private object Keys{val UNLOCKED=booleanPreferencesKey("admin_unlocked");val EXPIRY=stringPreferencesKey("admin_session_expires_at");val PREFIX=stringPreferencesKey("seller_prefix");val VERIFIED=booleanPreferencesKey("hmac_verified");val URL=stringPreferencesKey("provider_base_url");val LIMIT=stringPreferencesKey("token_limit");val FORMAT=stringPreferencesKey("provider_format");val IMAGES=booleanPreferencesKey("supports_images");val DOCUMENTS=booleanPreferencesKey("supports_documents")}
 val stateFlow:Flow<AdminSessionState> = context.adminSessionDataStore.data.map{p->val expiry=p[Keys.EXPIRY]?.toLongOrNull()?:0L;val token=secrets.get("admin_session_token");AdminSessionState((p[Keys.UNLOCKED]?:false)&&expiry>System.currentTimeMillis()&&token.isNotBlank(),expiry,p[Keys.PREFIX]?:"",p[Keys.VERIFIED]?:false,token,p[Keys.URL]?:"https://api.openai.com/v1",secrets.get("api_key"),p[Keys.LIMIT]?.toIntOrNull()?:4096,runCatching{ProviderFormat.valueOf(p[Keys.FORMAT]?:ProviderFormat.OPENAI_COMPATIBLE.name)}.getOrDefault(ProviderFormat.OPENAI_COMPATIBLE),p[Keys.IMAGES]?:false,p[Keys.DOCUMENTS]?:false)}
 suspend fun saveHmacSession(prefix:String,token:String,expiresAtMs:Long){require(prefix.matches(Regex("[A-HJ-NP-Z2-9]{4}")));require(token.matches(Regex("[a-fA-F0-9]{64}")));require(expiresAtMs>System.currentTimeMillis());secrets.put("admin_session_token",token);context.adminSessionDataStore.edit{it[Keys.PREFIX]=prefix.uppercase();it[Keys.VERIFIED]=true;it[Keys.UNLOCKED]=true;it[Keys.EXPIRY]=expiresAtMs.toString()}}
 suspend fun clearAdminSession(){secrets.put("admin_session_token","");context.adminSessionDataStore.edit{it[Keys.UNLOCKED]=false;it[Keys.VERIFIED]=false;it[Keys.EXPIRY]="0"}}
 suspend fun saveProviderConfig(baseUrl:String,apiKey:String,tokenLimit:Int){val parsed=baseUrl.trim().toHttpUrlOrNull()?:throw IllegalArgumentException("Base URL tidak valid.");require(parsed.scheme=="https"){"Base URL wajib menggunakan HTTPS."};require(apiKey.isNotBlank()){"API key wajib diisi."};require(tokenLimit in 1..32768);secrets.put("api_key",apiKey.trim());context.adminSessionDataStore.edit{it[Keys.URL]=baseUrl.trim().trimEnd('/');it[Keys.LIMIT]=tokenLimit.toString()}}
 suspend fun saveModelCapabilities(format:ProviderFormat,supportsImages:Boolean,supportsDocuments:Boolean){context.adminSessionDataStore.edit{it[Keys.FORMAT]=format.name;it[Keys.IMAGES]=supportsImages;it[Keys.DOCUMENTS]=supportsDocuments}}
 fun clearProviderApiKey(){secrets.put("api_key","")}
}
