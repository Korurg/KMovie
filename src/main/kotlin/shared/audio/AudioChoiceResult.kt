package com.github.korurg.shared.audio

/** The user's dubbing pick and whether it should be remembered for the season. */
data class AudioChoiceResult(
    /** Chosen option. */
    val option: AudioOption,
    /** Whether the user asked to remember the pick for the season. */
    val rememberForSeason: Boolean = false,
)
