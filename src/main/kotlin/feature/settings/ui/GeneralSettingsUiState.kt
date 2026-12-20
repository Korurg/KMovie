package com.github.korurg.feature.settings.ui

import com.github.korurg.feature.settings.domain.LogLevelOption
import com.github.korurg.shared.language.Language

/** Immutable state of the general settings screen. */
data class GeneralSettingsUiState(
    /** Current UI language. */
    val language: Language = Language.EN,
    /** Data root being edited. */
    val root: String = "",
    /** Persisted data root. */
    val savedRoot: String = "",
    /** Resolved root path, shown under the field. */
    val resolvedRoot: String = "",
    /** Whether the typed root is absolute. */
    val rootValid: Boolean = true,
    /** Whether the typed root differs from the persisted one. */
    val rootPending: Boolean = false,
    /** Current log level. */
    val logLevel: LogLevelOption = LogLevelOption.INFO,
)
