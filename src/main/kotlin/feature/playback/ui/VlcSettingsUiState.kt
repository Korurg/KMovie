package com.github.korurg.feature.playback.ui

import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the VLC settings screen. */
data class VlcSettingsUiState(
    /** Path to the VLC executable. */
    val path: String = "",
    /** Whether detection is running. */
    val detecting: Boolean = false,
    /** Last detection or save outcome. */
    val messageKey: MessageKey? = null,
    /** Optional detail shown under the message. */
    val messageDetail: String? = null,
)
