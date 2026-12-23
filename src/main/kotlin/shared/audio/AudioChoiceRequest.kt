package com.github.korurg.shared.audio

/**
 * One pending dubbing choice: the options offered and whether the dialog may
 * remember the pick for the season of the episode being started.
 */
data class AudioChoiceRequest(
    /** Options offered to the user. */
    val options: List<AudioOption>,
    /** Whether the dialog should offer "remember for the season". */
    val canRememberForSeason: Boolean = false,
)
