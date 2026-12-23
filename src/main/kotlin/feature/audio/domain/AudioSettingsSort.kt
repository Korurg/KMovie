package com.github.korurg.feature.audio.domain

/** Order of the audio settings list. */
enum class AudioSettingsSort {
    /** Most wanted first, then by name. */
    RATING,

    /** Alphabetical by name, then by priority. */
    NAME,
}
