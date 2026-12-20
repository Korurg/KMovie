package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption

/** Watch pipeline adapter; the search feature only knows its own models. */
interface SearchWatchPort {
    /** Adds and plays [result], asking the screen for a dubbing choice through [pickAudio]. */
    suspend fun watch(
        result: SearchRelease,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ): SearchWatchOutcome
}
