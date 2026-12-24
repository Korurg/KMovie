package com.github.korurg.feature.ai.ui

import com.github.korurg.feature.ai.domain.LlmApiTypeOption

/** Immutable state of the LLM settings section. */
data class LlmSettingsUiState(
    /** Provider name or identifier. */
    val provider: String = "",
    /** Selected API type. */
    val apiType: LlmApiTypeOption = LlmApiTypeOption.COMPLETIONS,
    /** Model name used by the provider. */
    val model: String = "",
    /** Provider server address. */
    val address: String = "",
    /** Provider API key. */
    val apiKey: String = "",
)
