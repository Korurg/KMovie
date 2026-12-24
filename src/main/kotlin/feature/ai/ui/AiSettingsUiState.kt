package com.github.korurg.feature.ai.ui

import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the AI settings screen. */
data class AiSettingsUiState(
    /** LLM connection settings. */
    val llm: LlmSettingsUiState = LlmSettingsUiState(),
    /** JEV connection settings. */
    val jev: JevSettingsUiState = JevSettingsUiState(),
    /** Last save error. */
    val messageKey: MessageKey? = null,
)
