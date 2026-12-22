package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * Application update preferences.
 *
 * [checkOnStartup] only affects later launches: switching it stores the value for the
 * next start and does not change the current session or a manual check.
 */
@Serializable
data class UpdateConfig(
    /** Whether to check GitHub for a newer stable release when the app starts. */
    val checkOnStartup: Boolean = true,
)
