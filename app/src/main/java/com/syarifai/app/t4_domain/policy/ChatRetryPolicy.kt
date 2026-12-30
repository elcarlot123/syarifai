package com.syarifai.app.t4_domain.policy

import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.ChatSession
import com.syarifai.app.t4_domain.model.MessageDeliveryStatus
import com.syarifai.app.t4_domain.model.MessageRole

/** Pure transitions for retrying the same persisted user message. */
object ChatRetryPolicy {
    fun markSending(session: ChatSession, messageId: String): ChatSession =
        updateUser(session, messageId) {
            it.copy(deliveryStatus = MessageDeliveryStatus.SENDING, deliveryError = null)
        }

    fun markFailed(session: ChatSession, messageId: String, error: String): ChatSession =
        updateUser(session, messageId) {
            it.copy(deliveryStatus = MessageDeliveryStatus.FAILED, deliveryError = error)
        }

    fun complete(session: ChatSession, messageId: String, reply: String, replyId: String): ChatSession {
        val sent = updateUser(session, messageId) {
            it.copy(deliveryStatus = MessageDeliveryStatus.SENT, deliveryError = null)
        }
        if (sent.messages.any { it.id == replyId }) return sent
        return sent.copy(messages = sent.messages + ChatMessage(
            id = replyId, role = MessageRole.ASSISTANT, content = reply
        ), updatedAtMs = System.currentTimeMillis())
    }

    fun requestHistory(session: ChatSession, messageId: String): List<ChatMessage> {
        val target = session.messages.indexOfFirst { it.id == messageId }
        require(target >= 0 && session.messages[target].role == MessageRole.USER) {
            "Pesan pengguna untuk retry tidak ditemukan."
        }
        return session.messages.take(target + 1).filterIndexed { index, message ->
            index == target || message.deliveryStatus == MessageDeliveryStatus.SENT
        }
    }

    private fun updateUser(
        session: ChatSession,
        messageId: String,
        transform: (ChatMessage) -> ChatMessage
    ): ChatSession {
        var found = false
        val messages = session.messages.map { message ->
            if (message.id == messageId && message.role == MessageRole.USER) {
                found = true
                transform(message)
            } else message
        }
        require(found) { "Pesan pengguna untuk retry tidak ditemukan." }
        return session.copy(messages = messages, updatedAtMs = System.currentTimeMillis())
    }
}
