package com.github.korurg.feature.playback.domain

import com.github.korurg.shared.audio.AudioOption

/** User actions of the post-start dubbing dialog. */
sealed interface PlaybackAudioPromptEvent {
    /** The user picked [option], optionally remembering it for the season. */
    data class Picked(
        /** Picked option. */
        val option: AudioOption,
        /** Whether to remember the pick for the season. */
        val rememberForSeason: Boolean,
    ) : PlaybackAudioPromptEvent

    /** The user changed the rating of [option] to [rating]. */
    data class Rated(
        /** Option whose studio changed. */
        val option: AudioOption,
        /** New rating. */
        val rating: Int,
    ) : PlaybackAudioPromptEvent

    /** The dialog was dismissed without choosing. */
    data object Dismissed : PlaybackAudioPromptEvent
}
