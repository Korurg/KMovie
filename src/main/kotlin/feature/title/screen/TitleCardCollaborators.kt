package com.github.korurg.feature.title.screen

import com.github.korurg.feature.title.domain.TitleAudioPort
import com.github.korurg.feature.title.domain.TitleCollectionPort
import com.github.korurg.feature.title.domain.TitlePlaybackPort
import com.github.korurg.feature.title.domain.TitleWatchPort
import com.github.korurg.shared.ranking.ReleaseRankingPort
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Cross-feature ports hidden inside the title card module. */
internal class TitleCardCollaborators(
    /** Collection status and favourite marks of titles. */
    val collection: TitleCollectionPort,
    /** Release ranking. */
    val ranking: ReleaseRankingPort,
    /** Watch pipeline. */
    val watch: TitleWatchPort,
    /** Dubbing options and ratings. */
    val audio: TitleAudioPort,
    /** Player. */
    val playback: TitlePlaybackPort,
    /** Dispatcher for blocking card I/O. */
    val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
)
