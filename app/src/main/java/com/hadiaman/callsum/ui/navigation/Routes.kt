package com.hadiaman.callsum.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object CallsRoute

@Serializable
data class CallRoute(val id: Long)

@Serializable
data object SettingsRoute
