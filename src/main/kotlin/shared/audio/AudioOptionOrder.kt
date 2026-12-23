package com.github.korurg.shared.audio

/** Lowest studio priority. */
const val AUDIO_RATING_MIN: Int = 1

/** Highest studio priority. */
const val AUDIO_RATING_MAX: Int = 5

/** Priority given to a studio the user has not rated yet. */
const val AUDIO_RATING_DEFAULT: Int = 3

/** Options offered to the user, most wanted first. */
fun orderedAudioOptions(options: List<AudioOption>): List<AudioOption> =
    options.sortedByDescending { it.rating.coerceIn(AUDIO_RATING_MIN, AUDIO_RATING_MAX) }
