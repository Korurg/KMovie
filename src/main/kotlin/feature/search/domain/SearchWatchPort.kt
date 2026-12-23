package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.release.SearchResult

/** Runs the watch/audio pipeline for one search release. */
interface SearchWatchPort {
    /** Watches [result], asking for an audio choice through [pickAudio] when needed. */
    suspend fun watch(
        result: SearchResult,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ): SearchWatchOutcome
}
