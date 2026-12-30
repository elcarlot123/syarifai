package com.syarifai.app.t3_feature.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syarifai.app.t1_entry.SyarifAiApp
import com.syarifai.app.t4_domain.model.ActiveEntitlement
import com.syarifai.app.t4_domain.model.ChatAttachment
import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.ChatSession
import com.syarifai.app.t4_domain.model.MessageRole
import com.syarifai.app.t4_domain.model.MessageDeliveryStatus
import com.syarifai.app.t4_domain.policy.ChatRetryPolicy
import com.syarifai.app.t4_domain.model.ProviderModelInfo
import com.syarifai.app.t4_domain.policy.ChatLockPolicy
import com.syarifai.app.t4_domain.policy.ChatLockState
import com.syarifai.app.t5_data.network.OpenAiCompatibleAdapter
import com.syarifai.app.t5_data.network.AnthropicMessagesAdapter
import com.syarifai.app.t5_data.network.ProviderAdapter
import com.syarifai.app.t5_data.security.ProviderFormat
import com.syarifai.app.t5_data.network.ProviderConfig
import com.syarifai.app.t5_data.network.ProviderPayloadRules
import com.syarifai.app.t5_data.network.ProvisioningGateApi
import com.syarifai.app.t5_data.security.AdminSessionStore
import com.syarifai.app.t5_data.storage.ChatRepository
import com.syarifai.app.t5_data.storage.AttachmentStorage
import com.syarifai.app.t5_data.storage.DocumentTextExtractor
import com.syarifai.app.t5_data.storage.DocumentExtractResult
import com.syarifai.app.t4_domain.model.ModelCapabilities
import android.net.Uri
import com.syarifai.app.t5_data.storage.VoucherPrefsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val chatRepo = ChatRepository(app)
    private val attachmentStorage = AttachmentStorage(app)
    private val voucherStore = VoucherPrefsStore(app)
    private val adminStore = AdminSessionStore(app)
    private val openAiAdapter: ProviderAdapter = OpenAiCompatibleAdapter(app.contentResolver)
    private val anthropicAdapter: ProviderAdapter = AnthropicMessagesAdapter(app.contentResolver)
    private fun adapterFor(format: ProviderFormat): ProviderAdapter = when (format) {
        ProviderFormat.OPENAI_COMPATIBLE -> openAiAdapter
        ProviderFormat.ANTHROPIC_MESSAGES -> anthropicAdapter
    }
    private val provisioningApi = ProvisioningGateApi()

    val sessions: StateFlow<List<ChatSession>> = chatRepo.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val entitlement: StateFlow<ActiveEntitlement> = voucherStore.entitlementFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveEntitlement())

    val lockState: StateFlow<ChatLockState> = entitlement
        .map { ChatLockPolicy.evaluate(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ChatLockState.Locked("Memeriksa status voucher...")
        )

    private val _currentSession = MutableStateFlow(
        ChatSession(id = UUID.randomUUID().toString(), title = "Chat Baru")
    )
    val currentSession: StateFlow<ChatSession> = _currentSession.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<ChatAttachment>> = _pendingAttachments.asStateFlow()

    private val _models = MutableStateFlow<List<ProviderModelInfo>>(
        listOf(ProviderModelInfo("gpt-4o-mini", "gpt-4o-mini"))
    )
    val models: StateFlow<List<ProviderModelInfo>> = _models.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _activationStatus = MutableStateFlow("")
    val activationStatus: StateFlow<String> = _activationStatus.asStateFlow()

    fun refreshModels() {
        viewModelScope.launch {
            val admin = adminStore.stateFlow.first()
            if (admin.apiKey.isBlank()) return@launch
            adapterFor(admin.providerFormat).fetchModels(
                ProviderConfig(
                    baseUrl = admin.baseUrl,
                    apiKey = admin.apiKey,
                    modelId = _currentSession.value.modelId,
                    maxTokens = admin.tokenLimit
                )
            ).onSuccess { if (it.isNotEmpty()) _models.value = it }
        }
    }

    fun selectModel(modelId: String) {
        _currentSession.value = _currentSession.value.copy(modelId = modelId)
    }

    fun startNewChat(temporary: Boolean = false) {
        _currentSession.value = ChatSession(
            id = UUID.randomUUID().toString(),
            title = if (temporary) "Chat Sementara" else "Chat Baru",
            isTemporary = temporary,
            modelId = _currentSession.value.modelId
        )
        _pendingAttachments.value = emptyList()
    }

    fun openSession(sessionId: String) {
        val found = sessions.value.firstOrNull { it.id == sessionId } ?: return
        _currentSession.value = found
    }

    fun addAttachment(attachment: ChatAttachment) {
        runCatching {
            attachmentStorage.import(Uri.parse(attachment.uriString), attachment.name)
        }.onSuccess { stored ->
            _pendingAttachments.value = _pendingAttachments.value + stored
        }.onFailure {
            _activationStatus.value = "Lampiran gagal diproses: ${it.message}"
        }
    }

    fun removeAttachment(id: String) {
        val removed = _pendingAttachments.value.firstOrNull { it.id == id }
        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == id }
        removed?.let(attachmentStorage::remove)
    }

    fun sendMessage(text: String) {
        val clean = text.trim()
        val selectedAttachments = _pendingAttachments.value
        if ((clean.isEmpty() && selectedAttachments.isEmpty()) || _isSending.value) return
        if (lockState.value is ChatLockState.Locked) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = MessageRole.USER,
            content = clean,
            attachments = selectedAttachments,
            deliveryStatus = MessageDeliveryStatus.SENDING
        )
        val updated = _currentSession.value.copy(
            title = if (_currentSession.value.messages.isEmpty()) clean.take(28) else _currentSession.value.title,
            messages = _currentSession.value.messages + userMsg,
            updatedAtMs = System.currentTimeMillis()
        )
        _currentSession.value = updated
        _isSending.value = true
        deliverMessage(updated, userMsg.id, selectedAttachments)
    }

    fun retryMessage(messageId: String) {
        if (_isSending.value || lockState.value is ChatLockState.Locked) return
        val current = _currentSession.value
        val target = current.messages.firstOrNull { it.id == messageId } ?: return
        if (target.role != MessageRole.USER || target.deliveryStatus == MessageDeliveryStatus.SENT) return
        val retrying = runCatching { ChatRetryPolicy.markSending(current, messageId) }.getOrNull() ?: return
        _currentSession.value = retrying
        _isSending.value = true
        deliverMessage(retrying, messageId, emptyList())
    }

    private fun deliverMessage(baseSession: ChatSession, messageId: String, newlySelected: List<ChatAttachment>) {
        viewModelScope.launch {
            try {
                // Write-ahead persistence stores message ID and app-private attachment references before network I/O.
                chatRepo.saveSession(baseSession)
                val admin = adminStore.stateFlow.first()
                // Unknown models are text-only until capabilities are explicitly verified.
                val capabilities = ModelCapabilities(supportsText = true, supportsImages = admin.supportsImages, supportsDocuments = admin.supportsDocuments)
                val requestHistory = prepareDocumentContext(ChatRetryPolicy.requestHistory(baseSession, messageId), capabilities)
                val replyResult = adapterFor(admin.providerFormat).send(
                    config = ProviderConfig(
                        baseUrl = admin.baseUrl,
                        apiKey = admin.apiKey,
                        modelId = baseSession.modelId,
                        maxTokens = admin.tokenLimit
                    ),
                    history = requestHistory,
                    capabilities = capabilities
                )
                replyResult.fold(
                    onSuccess = { assistantText ->
                        val completed = ChatRetryPolicy.complete(
                            baseSession, messageId, assistantText, UUID.randomUUID().toString()
                        )
                        if (_currentSession.value.id == baseSession.id) _currentSession.value = completed
                        chatRepo.saveSession(completed)
                        if (newlySelected.isNotEmpty()) {
                            val sentIds = newlySelected.map { it.id }.toSet()
                            _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id in sentIds }
                        }
                    },
                    onFailure = { error -> persistFailure(baseSession, messageId, error.message) }
                )
            } catch (error: Exception) {
                persistFailure(baseSession, messageId, error.message)
            } finally {
                _isSending.value = false
            }
        }
    }

    private suspend fun prepareDocumentContext(
        history: List<ChatMessage>,
        capabilities: ModelCapabilities
    ): List<ChatMessage> = history.map { message ->
        if (message.role != MessageRole.USER) return@map message
        val docs = message.attachments.filterNot { it.mimeType.lowercase().startsWith("image/") }
        if (docs.isEmpty()) return@map message
        if (!capabilities.supportsDocuments) {
            throw IllegalStateException("Model aktif tidak mendukung dokumen: ${docs.first().name}")
        }
        val extracted = docs.map { attachment ->
            val mime = attachment.mimeType.ifBlank {
                when {
                    attachment.name.endsWith(".pdf", true) -> "application/pdf"
                    attachment.name.endsWith(".docx", true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    else -> "text/plain"
                }
            }
            when (val result = DocumentTextExtractor.extractFromUri(
                getApplication(), Uri.parse(attachment.uriString), mime, attachment.name
            )) {
                is DocumentExtractResult.Success -> attachment.name to result.text
                is DocumentExtractResult.Failure -> throw IllegalStateException(result.reason)
            }
        }
        message.copy(
            content = ProviderPayloadRules.composeDocumentPrompt(message.content, extracted),
            attachments = message.attachments.filter { it.mimeType.lowercase().startsWith("image/") }
        )
    }

    private suspend fun persistFailure(baseSession: ChatSession, messageId: String, reason: String?) {
        val failed = runCatching {
            ChatRetryPolicy.markFailed(
                baseSession, messageId, reason ?: "Kesalahan jaringan atau provider tidak diketahui."
            )
        }.getOrNull() ?: return
        if (_currentSession.value.id == baseSession.id) _currentSession.value = failed
        chatRepo.saveSession(failed)
    }

    fun togglePinCurrent() {
        val id = _currentSession.value.id
        _currentSession.value = _currentSession.value.copy(isPinned = !_currentSession.value.isPinned)
        viewModelScope.launch { chatRepo.togglePin(id) }
    }

    fun toggleArchiveCurrent() {
        val id = _currentSession.value.id
        viewModelScope.launch { chatRepo.toggleArchive(id) }
    }

    fun exportCurrentAsText(): String = chatRepo.exportSessionAsText(_currentSession.value)

    fun activateVoucher(username: String, code: String) {
        viewModelScope.launch {
            val current = voucherStore.entitlementFlow.first()
            val deviceId = SyarifAiApp.instance.deviceId
            val resp = provisioningApi.redeemVoucher(
                code = code,
                username = username,
                deviceId = deviceId,
                currentExpiresAtMs = current.expiresAtMs
            )
            if (resp.ok) {
                voucherStore.saveEntitlement(
                    current.copy(
                        username = username.trim(),
                        deviceId = deviceId,
                        sellerPrefix = resp.sellerPrefix,
                        expiresAtMs = resp.newExpiresAtMs,
                        remainingTokens = current.remainingTokens + resp.tokenQuotaAdded,
                        redeemedVoucherCodes = current.redeemedVoucherCodes + code.trim().uppercase(),
                        isRevoked = false
                    )
                )
                _activationStatus.value = "Voucher aktif! +${resp.durationDaysAdded} hari, +${resp.tokenQuotaAdded} token."
            } else {
                _activationStatus.value = resp.error
            }
        }
    }
}