package com.github.korurg.feature.search.ui

import com.github.korurg.shared.audio.AudioChoiceRequest

/** Pending dubbing choice of the watch flow. */
data class SearchAudioPickerUiState(
    /** Options and season flag offered for the release. */
    val request: AudioChoiceRequest,
)
