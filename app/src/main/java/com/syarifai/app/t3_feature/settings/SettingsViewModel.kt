package com.syarifai.app.t3_feature.settings
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syarifai.app.t5_data.network.ProvisioningGateApi
import com.syarifai.app.t5_data.security.AdminSessionState
import com.syarifai.app.t5_data.security.AdminSessionStore
import com.syarifai.app.t5_data.security.ProviderFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
class SettingsViewModel(app:Application):AndroidViewModel(app){
 private val store=AdminSessionStore(app);private val api=ProvisioningGateApi()
 val sessionState:StateFlow<AdminSessionState> = store.stateFlow.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),AdminSessionState())
 private val _statusMessage=MutableStateFlow("");val statusMessage:StateFlow<String> = _statusMessage.asStateFlow()
 fun saveProviderConfig(baseUrl:String,apiKey:String,tokenLimit:Int){viewModelScope.launch{runCatching{store.saveProviderConfig(baseUrl,apiKey,tokenLimit)}.onSuccess{_statusMessage.value="Konfigurasi provider & token berhasil disimpan."}.onFailure{_statusMessage.value=it.message?:"Gagal menyimpan konfigurasi."}}}
 fun saveModelCapabilities(format:ProviderFormat,images:Boolean,documents:Boolean){viewModelScope.launch{runCatching{store.saveModelCapabilities(format,images,documents)}.onSuccess{_statusMessage.value="Format provider dan capability model tersimpan."}.onFailure{_statusMessage.value=it.message?:"Gagal menyimpan capability."}}}
 fun verifyHmacChallenge(challenge:String,nonce:String,signature:String){viewModelScope.launch{val result=api.verifyAdminHmac(challenge,nonce,signature);if(result.ok&&result.sessionToken.isNotBlank()&&result.expiresAtMs>System.currentTimeMillis()){runCatching{store.saveHmacSession(result.sellerPrefix,result.sessionToken,result.expiresAtMs)}.onSuccess{_statusMessage.value="HMAC valid. Sesi admin tersimpan."}.onFailure{_statusMessage.value="HMAC valid, penyimpanan sesi gagal: "+(it.message?:"unknown")}}else{_statusMessage.value="Verifikasi HMAC gagal: "+result.error}}}
 fun logoutAdmin(){viewModelScope.launch{val result=api.logoutAdmin(sessionState.value.sessionToken);if(result.ok){store.clearAdminSession();_statusMessage.value="Sesi admin berhasil dicabut."}else _statusMessage.value=result.error}}
}
