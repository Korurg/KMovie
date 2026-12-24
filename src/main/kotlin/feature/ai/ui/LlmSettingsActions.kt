package com.github.korurg.feature.ai.ui

import com.github.korurg.feature.ai.domain.LlmApiTypeOption

/** Callbacks of the LLM settings section. */
data class LlmSettingsActions(
    /** Provider changed. */
    val onProviderChange: (String) -> Unit,
    /** API type selected. */
    val onApiTypeChange: (LlmApiTypeOption) -> Unit,
    /** Model changed. */
    val onModelChange: (String) -> Unit,
    /** Address changed. */
    val onAddressChange: (String) -> Unit,
    /** API key changed. */
    val onApiKeyChange: (String) -> Unit,
)
