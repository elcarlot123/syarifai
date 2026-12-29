package com.syarifai.app.t2_navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data class Chat(
        val sessionId: String? = null,
        val temporary: Boolean = false
    ) : AppRoute

    @Serializable
    data object Settings : AppRoute
}