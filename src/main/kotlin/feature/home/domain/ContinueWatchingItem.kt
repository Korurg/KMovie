package com.github.korurg.feature.home.domain

/**
 * One card of the "continue watching" rail.
 *
 * [tmdbPosterPath] is filled when the torrent behind the resume point is linked to a
 * TMDB title; without a TMDB integration, or for a torrent that was never picked
 * through one, the card falls back to the Jackett release title and its quality badge.
 */
data class ContinueWatchingItem(
    val torrentHash: String,
    val filePath: String,
    val fileIndex: Int,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val finished: Boolean,
    /** Release or torrent title, used when no TMDB title is linked. */
    val title: String,
    val tracker: String?,
    val quality: String?,
    val tmdbTitle: String?,
    val tmdbPosterPath: String?,
    val lastWatchedAt: Long,
    /**
     * Whether the title behind the resume point is a series.
     *
     * A resume note carries it so the card it opens knows where to look for episodes
     * before any metadata arrives; a film simply has none.
     */
    val mediaType: com.github.korurg.shared.media.MediaType = com.github.korurg.shared.media.MediaType.MOVIE,
    /** Season and episode the user stopped at, parsed from the file name; null for a film. */
    val season: Int? = null,
    val episode: Int? = null,
)
