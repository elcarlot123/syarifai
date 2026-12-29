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

private val Context.adminSessionDataStore by preferencesDataStore(name = "syarif_admin_session")

data class AdminSessionState(
    val isUnlocked: Boolean = false,
    val expiresAtMs: Long = 0L,
    val sellerPrefix: String = "",
    val hmacVerified: Boolean = false,
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val tokenLimit: Int = 4096
)

/** AES/GCM encryption backed by an Android Keystore key; only ciphertext is stored in preferences. */
private class KeystoreSecretStore(context: Context) {
    private val prefs = context.getSharedPreferences("syarif_admin_secrets", Context.MODE_PRIVATE)
    private val alias = "syarif_admin_api_key_v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun put(value: String) {
        if (value.isBlank()) {
            prefs.edit().remove("api_key_ciphertext").apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        prefs.edit().putString("api_key_ciphertext", Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
    }

    fun get(): String {
        val packed = prefs.getString("api_key_ciphertext", null) ?: return ""
        return runCatching {
            val bytes = Base64.decode(packed, Base64.NO_WRAP)
            require(bytes.size > 12)
            val iv = bytes.copyOfRange(0, 12)
            val encrypted = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }
}

class AdminSessionStore(private val context: Context) {
    private val secrets = KeystoreSecretStore(context)

    private object Keys {
        val IS_UNLOCKED = booleanPreferencesKey("admin_unlocked")
        val EXPIRES_AT = stringPreferencesKey("admin_session_expires_at")
        val SELLER_PREFIX = stringPreferencesKey("seller_prefix")
        val HMAC_VERIFIED = booleanPreferencesKey("hmac_verified")
        val BASE_URL = stringPreferencesKey("provider_base_url")
        val TOKEN_LIMIT = stringPreferencesKey("token_limit")
    }

    val stateFlow: Flow<AdminSessionState> = context.adminSessionDataStore.data.map { prefs ->
        AdminSessionState(
            isUnlocked = (prefs[Keys.IS_UNLOCKED] ?: false) &&
                (prefs[Keys.EXPIRES_AT]?.toLongOrNull() ?: 0L) > System.currentTimeMillis(),
            expiresAtMs = prefs[Keys.EXPIRES_AT]?.toLongOrNull() ?: 0L,
            sellerPrefix = prefs[Keys.SELLER_PREFIX] ?: "",
            hmacVerified = prefs[Keys.HMAC_VERIFIED] ?: false,
            baseUrl = prefs[Keys.BASE_URL] ?: "https://api.openai.com/v1",
            apiKey = secrets.get(),
            tokenLimit = prefs[Keys.TOKEN_LIMIT]?.toIntOrNull() ?: 4096
        )
    }

    suspend fun setUnlocked(unlocked: Boolean) {
        context.adminSessionDataStore.edit {
            it[Keys.IS_UNLOCKED] = unlocked
            it[Keys.EXPIRES_AT] = if (unlocked) {
                (System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000).toString()
            } else "0"
        }
    }

    suspend fun saveHmacSellerPrefix(prefix4: String) {
        context.adminSessionDataStore.edit {
            it[Keys.SELLER_PREFIX] = prefix4.uppercase().take(4)
            it[Keys.HMAC_VERIFIED] = true
            it[Keys.IS_UNLOCKED] = true
            it[Keys.EXPIRES_AT] = (System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000).toString()
        }
    }

    suspend fun saveProviderConfig(baseUrl: String, apiKey: String, tokenLimit: Int) {
        val parsed = baseUrl.trim().toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Base URL tidak valid.")
        require(parsed.scheme == "https") { "Base URL wajib menggunakan HTTPS." }
        require(apiKey.isNotBlank()) { "API key wajib diisi." }
        require(tokenLimit in 1..32768) { "Batas token di luar rentang." }
        secrets.put(apiKey.trim())
        context.adminSessionDataStore.edit {
            it[Keys.BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.TOKEN_LIMIT] = tokenLimit.toString()
        }
    }

    fun clearProviderApiKey() {
        secrets.put("")
    }
}
