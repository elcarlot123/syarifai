package com.syarifai.app.t5_data.network

import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.ModelCapabilities
import com.syarifai.app.t4_domain.model.ProviderModelInfo

data class ProviderConfig(
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String,
    val modelId: String = "gpt-4o-mini",
    val maxTokens: Int = 4096
)

sealed class ChatRequestFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidProviderUrl : ChatRequestFailure("URL provider harus HTTPS dan valid.")
    class UnsupportedCapability(kind: String) : ChatRequestFailure("Model tidak mendukung input $kind.")
    class AttachmentUnavailable(name: String, cause: Throwable? = null) :
        ChatRequestFailure("Lampiran tidak dapat dibaca: $name", cause)
    class PayloadRejected(message: String) : ChatRequestFailure(message)
}

interface ProviderAdapter {
    val id: String
    suspend fun fetchModels(config: ProviderConfig): Result<List<ProviderModelInfo>>
    suspend fun send(
        config: ProviderConfig,
        history: List<ChatMessage>,
        capabilities: ModelCapabilities
    ): Result<String>
}

/**
 * Registry eksplisit. Kemampuan model tidak disimpulkan dari nama atau ID model.
 * Integrator dapat mendaftarkan metadata capability yang telah diverifikasi.
 */
class ModelCapabilityRegistry {
    private val entries = mutableMapOf<Pair<String, String>, ModelCapabilities>()

    @Synchronized
    fun register(providerId: String, modelId: String, capabilities: ModelCapabilities) {
        require(providerId.isNotBlank() && modelId.isNotBlank())
        entries[providerId to modelId] = capabilities
    }

    @Synchronized
    fun get(providerId: String, modelId: String): ModelCapabilities? =
        entries[providerId to modelId]

    @Synchronized
    fun clear() = entries.clear()
}

/** Pure payload rules shared by adapters and unit tests. */
object ProviderPayloadRules {
    fun requireImageSupport(
        attachments: List<com.syarifai.app.t4_domain.model.ChatAttachment>,
        capabilities: ModelCapabilities
    ) {
        if (attachments.any { it.mimeType.lowercase().startsWith("image/") } && !capabilities.supportsImages) {
            throw ChatRequestFailure.UnsupportedCapability("gambar/vision")
        }
    }

    fun composeDocumentPrompt(original: String, documents: List<Pair<String, String>>): String {
        if (documents.isEmpty()) return original
        val sections = documents.map { (name, text) -> "[Dokumen: $name]\n$text" }
        return (listOf(original).filter { it.isNotBlank() } + sections).joinToString("\n\n")
    }
}
