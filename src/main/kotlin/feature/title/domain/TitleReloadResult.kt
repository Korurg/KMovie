package com.github.korurg.feature.title.domain

/** Refreshed blocks of a title after playback or a watch. */
data class TitleReloadResult(
    /** Series block. */
    val episodes: TitleEpisodesModel,
    /** Torrents of the title, newest first. */
    val torrents: List<TitleTorrent>,
)
