package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.release.SearchResult

/** Runs the watch/audio pipeline for one search release. */
interface SearchWatchPort {
    /** Watches [result], asking for an audio choice through [pickAudio] when needed. */
    suspend fun watch(result: SearchResult, pickAudio: suspend (List<AudioOption>) -> AudioOption?): SearchWatchOutcome
}
