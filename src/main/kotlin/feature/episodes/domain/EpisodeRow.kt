package com.github.korurg.feature.episodes.domain

import com.github.korurg.shared.episode.EpisodeRef

/**
 * One episode as the series block shows it.
 *
 * The row is assembled from three independent sources, and each may be missing: the
 * episode itself is known from TMDB metadata or from a file name, [filePath] is set
 * only when a torrent actually holds it, and [progress] only after a session. A row
 * with no file is still listed — it tells the user which episode to look for.
 */
data class EpisodeRow(
    /** Ref. */
    val ref: EpisodeRef,
    /** Localized episode name from TMDB; null for a release-born episode. */
    val name: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** TMDB still of the episode, used as its thumbnail. */
    val stillPath: String?,
    /** File of the torrent that plays this episode, `null` when it is not downloaded. */
    val filePath: String?,
    /** File name without its folder, shown under the episode name for identification. */
    val fileName: String? = filePath?.substringAfterLast('/'),
    /** File index. */
    val fileIndex: Int,
    /** Torrent hash. */
    val torrentHash: String?,
    val progress: EpisodeProgress?,
) {
    /** Whether available. */
    val available: Boolean get() = filePath != null
}
