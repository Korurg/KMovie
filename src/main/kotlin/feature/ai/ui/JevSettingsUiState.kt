package com.github.korurg.feature.ai.ui

/** Immutable state of the JEV settings section. */
data class JevSettingsUiState(
    /** Provider name or identifier. */
    val provider: String = "",
    /** Model name used by the provider. */
    val model: String = "",
    /** Provider server address. */
    val address: String = "",
    /** Provider API key. */
    val apiKey: String = "",
)
