package com.github.korurg.feature.title.domain

import com.github.korurg.shared.episode.EpisodeRef

/** One episode as the series block shows it. */
data class TitleEpisodeRow(
    /** Ref. */
    val ref: EpisodeRef,
    /** Localized episode name; null for a release-born episode. */
    val name: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** TMDB still of the episode. */
    val stillPath: String?,
    /** File of the torrent that plays this episode, `null` when it is not downloaded. */
    val filePath: String?,
    /** File name without its folder. */
    val fileName: String? = filePath?.substringAfterLast('/'),
    /** File index. */
    val fileIndex: Int,
    /** Torrent hash. */
    val torrentHash: String?,
    /** Progress. */
    val progress: TitleEpisodeProgress?,
) {
    /** Whether available. */
    val available: Boolean get() = filePath != null
}
