package com.github.korurg.feature.search.ui

import com.github.korurg.shared.audio.AudioOption

/** Pending dubbing choice of the watch flow. */
data class SearchAudioPickerUiState(
    /** Options offered for the release. */
    val options: List<AudioOption>,
)
