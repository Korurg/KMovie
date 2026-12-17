package com.github.korurg.feature.playback.ui

/** State shown by the VLC path editor. */
data class VlcPathUiState(
    /** Path. */
    val path: String,
    /** Whether detecting. */
    val detecting: Boolean,
    /** Message key. */
    val messageKey: String?,
    /** Message detail. */
    val messageDetail: String?,
)
