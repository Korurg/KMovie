package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption

/** User actions of the dubbing picker. */
sealed interface SearchAudioEvent {
    /** The user picked [option], optionally remembering it for the season. */
    data class Picked(
        /** Picked option. */
        val option: AudioOption,
        /** Whether to remember the pick for the season. */
        val rememberForSeason: Boolean,
    ) : SearchAudioEvent

    /** The picker was dismissed. */
    data object Dismissed : SearchAudioEvent

    /** The rating of [option] changes to [rating]. */
    data class Rated(val option: AudioOption, val rating: Int) : SearchAudioEvent
}
