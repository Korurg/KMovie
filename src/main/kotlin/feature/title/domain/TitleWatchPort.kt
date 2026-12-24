package com.github.korurg.feature.title.domain

import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.release.SearchResult
import kotlinx.coroutines.flow.StateFlow

/** Watching a release and the library's in-progress keys, a port to the library feature. */
interface TitleWatchPort {
    /** Keys of results that are being added to the library right now. */
    val inProgress: StateFlow<Set<String>>

    /** Adds the release to the library, picks its file and starts playback. */
    suspend fun watch(
        result: SearchResult,
        titleId: Long?,
        continued: EpisodeRef?,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int?,
    ): TitleWatchOutcome

    /** Adds the release to the library and starts exactly [episode] of its series. */
    suspend fun watchEpisode(
        result: SearchResult,
        titleId: Long?,
        episode: EpisodeRef,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int?,
    ): TitleWatchOutcome

    /** Plays an episode file already in the library, selecting its dubbing first. */
    suspend fun playEpisodeFile(
        playback: TitleEpisodePlayback,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ): TitleWatchOutcome
}
