package com.github.korurg.feature.title.domain

/** Ports the title card uses for ranking, watching and playback. */
data class TitleScenarioPorts(
    /** Release ranking. */
    val ranking: TitleRankingPort,
    /** Watch pipeline. */
    val watch: TitleWatchPort,
    /** Dubbing options and ratings. */
    val audio: TitleAudioPort,
    /** Player. */
    val playback: TitlePlaybackPort,
)
