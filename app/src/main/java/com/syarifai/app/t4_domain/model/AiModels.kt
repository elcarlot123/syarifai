package com.syarifai.app.t4_domain.model

import kotlinx.serialization.Serializable

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

@Serializable
data class ChatAttachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val uriString: String,
    val sizeBytes: Long = 0L
)

@Serializable
enum class MessageDeliveryStatus { SENDING, SENT, FAILED }

@Serializable
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val attachments: List<ChatAttachment> = emptyList(),
    val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENT,
    val deliveryError: String? = null
)

@Serializable
data class ChatSession(
    val id: String,
    val title: String,
    val messages: List<ChatMessage> = emptyList(),
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTemporary: Boolean = false,
    val modelId: String = "gpt-4o-mini",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class ProviderModelInfo(
    val id: String,
    val displayName: String,
    val supportsVision: Boolean = false,
    val supportsDocument: Boolean = false
)