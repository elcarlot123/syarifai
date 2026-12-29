package com.syarifai.app.t4_domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ModelCapabilities(
    val supportsText: Boolean = true,
    val supportsImages: Boolean = false,
    val supportsDocuments: Boolean = false,
    val supportsAudioInput: Boolean = false
)
