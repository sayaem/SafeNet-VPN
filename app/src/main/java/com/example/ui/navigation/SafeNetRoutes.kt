package com.example.ui.navigation

import kotlinx.serialization.Serializable

enum class TopTab {
    HOME, SERVERS, TOOLS, SETTINGS
}

sealed interface SafeNetRoute {
    @Serializable data object Splash : SafeNetRoute
    @Serializable data object Onboarding : SafeNetRoute
    @Serializable data object Home : SafeNetRoute
    @Serializable data object Servers : SafeNetRoute
    @Serializable data object Tools : SafeNetRoute
    @Serializable data object Settings : SafeNetRoute
    @Serializable data object ConnectedDetails : SafeNetRoute
    @Serializable data object SplitTunneling : SafeNetRoute
    @Serializable data object AdBlocker : SafeNetRoute
    @Serializable data object SpeedTest : SafeNetRoute
    @Serializable data object DataUsage : SafeNetRoute
    @Serializable data object Premium : SafeNetRoute
    @Serializable data object Feedback : SafeNetRoute
}
