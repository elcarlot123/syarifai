package com.syarifai.app.t5_data.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.syarifai.app.t4_domain.model.ActiveEntitlement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.voucherPrefsDataStore by preferencesDataStore(name = "syarif_voucher_prefs")

class VoucherPrefsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val entitlementKey = stringPreferencesKey("active_entitlement_json")

    val entitlementFlow: Flow<ActiveEntitlement> = context.voucherPrefsDataStore.data.map { prefs ->
        val raw = prefs[entitlementKey] ?: return@map ActiveEntitlement()
        runCatching { json.decodeFromString<ActiveEntitlement>(raw) }
            .getOrDefault(ActiveEntitlement())
    }

    suspend fun saveEntitlement(entitlement: ActiveEntitlement) {
        context.voucherPrefsDataStore.edit { prefs ->
            prefs[entitlementKey] = json.encodeToString(entitlement)
        }
    }

    suspend fun clearEntitlement() {
        context.voucherPrefsDataStore.edit { prefs ->
            prefs.remove(entitlementKey)
        }
    }
}