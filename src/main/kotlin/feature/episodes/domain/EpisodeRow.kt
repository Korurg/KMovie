package com.github.korurg.feature.episodes.domain

/**
 * One episode as the series block shows it.
 *
 * The row is assembled from three independent sources, and each may be missing: the
 * episode itself is known from TMDB metadata or from a file name, [filePath] is set
 * only when a torrent actually holds it, and [progress] only after a session. A row
 * with no file is still listed — it tells the user which episode to look for.
 */
data class EpisodeRow(
    val ref: EpisodeRef,
    /** Localized episode name from TMDB; null for a release-born episode. */
    val name: String?,
    val airDate: String?,
    val runtimeMinutes: Int?,
    /** TMDB still of the episode, used as its thumbnail. */
    val stillPath: String?,
    /** File of the torrent that plays this episode, `null` when it is not downloaded. */
    val filePath: String?,
    /** File name without its folder, shown under the episode name for identification. */
    val fileName: String? = filePath?.substringAfterLast('/'),
    val fileIndex: Int,
    val torrentHash: String?,
    val progress: EpisodeProgress?,
) {
    val available: Boolean get() = filePath != null
}

/**
 * How far one episode was watched.
 *
 * [watchedToEnd] and the playhead are independent: "watched" is a share of the length
 * and therefore a guess, so the last minutes are kept as a resume point even after the
 * episode counts as finished. [fraction] reports the guess for the season overview,
 * while [started] is what tells a half-watched episode from an untouched one.
 */
data class EpisodeProgress(
    val positionSeconds: Int,
    val durationSeconds: Int,
    val watchedToEnd: Boolean,
    val lastWatchedAt: Long,
) {
    val fraction: Float
        get() = when {
            watchedToEnd && positionSeconds <= 0 -> 1f
            durationSeconds <= 0 -> 0f
            else -> (positionSeconds.toFloat() / durationSeconds).coerceIn(0f, 1f)
        }

    val started: Boolean get() = watchedToEnd || positionSeconds > 0
}
