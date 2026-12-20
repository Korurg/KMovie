package com.github.korurg.feature.playback.ui

/** Immutable state of the VLC settings screen. */
data class VlcSettingsUiState(
    /** Path to the VLC executable. */
    val path: String = "",
    /** Whether detection is running. */
    val detecting: Boolean = false,
    /** i18n key of the last detection outcome. */
    val messageKey: String? = null,
    /** Optional detail shown under the message. */
    val messageDetail: String? = null,
)
