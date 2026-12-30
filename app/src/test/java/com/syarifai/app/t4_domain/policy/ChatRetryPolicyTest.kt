package com.syarifai.app.t4_domain.policy

import com.syarifai.app.t4_domain.model.ChatAttachment
import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.ChatSession
import com.syarifai.app.t4_domain.model.MessageDeliveryStatus
import com.syarifai.app.t4_domain.model.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatRetryPolicyTest {
    private fun failedSession() = ChatSession(
        id = "session",
        title = "test",
        messages = listOf(
            ChatMessage("old", MessageRole.USER, "ok"),
            ChatMessage(
                id = "retry-id", role = MessageRole.USER, content = "send",
                attachments = listOf(ChatAttachment("attachment-id", "photo.png", "image/png", "file:///photo.png")),
                deliveryStatus = MessageDeliveryStatus.FAILED,
                deliveryError = "offline"
            )
        )
    )

    @Test fun retryUpdatesExistingMessageAndRetainsAttachment() {
        val retried = ChatRetryPolicy.markSending(failedSession(), "retry-id")
        assertEquals(2, retried.messages.size)
        assertEquals("retry-id", retried.messages.last().id)
        assertEquals(listOf("attachment-id"), retried.messages.last().attachments.map { it.id })
        assertEquals(MessageDeliveryStatus.SENDING, retried.messages.last().deliveryStatus)
        assertNull(retried.messages.last().deliveryError)
    }

    @Test fun requestHistoryDoesNotResendOtherFailedMessages() {
        val source = failedSession().copy(messages = failedSession().messages + ChatMessage(
            "failed-later", MessageRole.USER, "not yet", deliveryStatus = MessageDeliveryStatus.FAILED
        ))
        assertEquals(listOf("old", "retry-id"), ChatRetryPolicy.requestHistory(source, "retry-id").map { it.id })
    }

    @Test fun failureAndSuccessReplaceStatusWithoutAddingUserBubble() {
        val failed = ChatRetryPolicy.markFailed(failedSession(), "retry-id", "timeout")
        val completed = ChatRetryPolicy.complete(failed, "retry-id", "answer", "reply-id")
        assertEquals(3, completed.messages.size)
        assertEquals("retry-id", completed.messages[1].id)
        assertEquals(MessageDeliveryStatus.SENT, completed.messages[1].deliveryStatus)
        assertEquals("reply-id", completed.messages.last().id)
    }

    @Test fun completionWithSameReplyIdIsIdempotent() {
        val once = ChatRetryPolicy.complete(failedSession(), "retry-id", "answer", "reply-id")
        val twice = ChatRetryPolicy.complete(once, "retry-id", "answer", "reply-id")
        assertEquals(once.messages.size, twice.messages.size)
    }
}
