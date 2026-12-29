package com.syarifai.app.t5_data.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.adminSessionDataStore by preferencesDataStore(name = "syarif_admin_session")

data class AdminSessionState(
    val isUnlocked: Boolean = false,
    val sellerPrefix: String = "",
    val hmacVerified: Boolean = false,
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val tokenLimit: Int = 4096
)

/**
 * Menyimpan sesi admin secara persisten TANPA auto-logout.
 */
class AdminSessionStore(private val context: Context) {

    private object Keys {
        val IS_UNLOCKED = booleanPreferencesKey("admin_unlocked")
        val SELLER_PREFIX = stringPreferencesKey("seller_prefix")
        val HMAC_VERIFIED = booleanPreferencesKey("hmac_verified")
        val BASE_URL = stringPreferencesKey("provider_base_url")
        val API_KEY = stringPreferencesKey("provider_api_key")
        val TOKEN_LIMIT = stringPreferencesKey("token_limit")
    }

    val stateFlow: Flow<AdminSessionState> = context.adminSessionDataStore.data.map { prefs ->
        AdminSessionState(
            isUnlocked = prefs[Keys.IS_UNLOCKED] ?: false,
            sellerPrefix = prefs[Keys.SELLER_PREFIX] ?: "",
            hmacVerified = prefs[Keys.HMAC_VERIFIED] ?: false,
            baseUrl = prefs[Keys.BASE_URL] ?: "https://api.openai.com/v1",
            apiKey = prefs[Keys.API_KEY] ?: "",
            tokenLimit = prefs[Keys.TOKEN_LIMIT]?.toIntOrNull() ?: 4096
        )
    }

    suspend fun setUnlocked(unlocked: Boolean) {
        context.adminSessionDataStore.edit { it[Keys.IS_UNLOCKED] = unlocked }
    }

    suspend fun saveHmacSellerPrefix(prefix4: String) {
        context.adminSessionDataStore.edit {
            it[Keys.SELLER_PREFIX] = prefix4.uppercase().take(4)
            it[Keys.HMAC_VERIFIED] = true
        }
    }

    suspend fun saveProviderConfig(baseUrl: String, apiKey: String, tokenLimit: Int) {
        context.adminSessionDataStore.edit {
            it[Keys.BASE_URL] = baseUrl.trim()
            it[Keys.API_KEY] = apiKey.trim()
            it[Keys.TOKEN_LIMIT] = tokenLimit.toString()
        }
    }
}