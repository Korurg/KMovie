package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption

/** User actions of the dubbing picker. */
sealed interface SearchAudioEvent {
    /** The user picked [option]. */
    data class Picked(val option: AudioOption) : SearchAudioEvent

    /** The picker was dismissed. */
    data object Dismissed : SearchAudioEvent

    /** The rating of [option] changes to [rating]. */
    data class Rated(val option: AudioOption, val rating: Int) : SearchAudioEvent
}
