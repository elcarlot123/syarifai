package com.syarifai.app.t5_data.network

import com.syarifai.app.t4_domain.model.ChatAttachment
import com.syarifai.app.t4_domain.model.ModelCapabilities
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderPayloadTest {
    @Test
    fun supportsImagesFalseRejectsImageAttachment() {
        val image = ChatAttachment("image-1", "photo.png", "image/png", "content://photo")
        val failure = try {
            ProviderPayloadRules.requireImageSupport(listOf(image), ModelCapabilities(supportsImages = false))
            null
        } catch (error: ChatRequestFailure.UnsupportedCapability) {
            error
        }
        assertTrue(failure is ChatRequestFailure.UnsupportedCapability)
    }

    @Test
    fun supportsDocumentsTrueInsertsExtractedTextIntoPrompt() {
        val prompt = ProviderPayloadRules.composeDocumentPrompt(
            "Tolong rangkum.",
            listOf("laporan.txt" to "Pendapatan naik 12 persen.")
        )
        assertTrue(prompt.contains("Tolong rangkum."))
        assertTrue(prompt.contains("[Dokumen: laporan.txt]"))
        assertTrue(prompt.contains("Pendapatan naik 12 persen."))
    }
}
