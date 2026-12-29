package com.syarifai.app.t3_feature.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syarifai.app.t5_data.network.ProvisioningGateApi
import com.syarifai.app.t5_data.security.AdminSessionState
import com.syarifai.app.t5_data.security.AdminSessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val sessionStore = AdminSessionStore(app)
    private val provisioningApi = ProvisioningGateApi()

    val sessionState: StateFlow<AdminSessionState> = sessionStore.stateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminSessionState())

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    fun saveProviderConfig(baseUrl: String, apiKey: String, tokenLimit: Int) {
        viewModelScope.launch {
            sessionStore.saveProviderConfig(baseUrl, apiKey, tokenLimit)
            _statusMessage.value = "Konfigurasi provider & token berhasil disimpan."
        }
    }

    fun verifyHmacChallenge(challenge: String, nonce: String, signature: String) {
        viewModelScope.launch {
            val result = provisioningApi.verifyAdminHmac(challenge, nonce, signature)
            if (result.ok) {
                sessionStore.saveHmacSellerPrefix(result.sellerPrefix)
                _statusMessage.value = "HMAC valid! Prefix penjual 4 karakter: ${result.sellerPrefix}"
            } else {
                _statusMessage.value = "Verifikasi HMAC gagal: ${result.error}"
            }
        }
    }

    fun setAdminUnlocked(unlocked: Boolean) {
        viewModelScope.launch {
            sessionStore.setUnlocked(unlocked)
        }
    }
}