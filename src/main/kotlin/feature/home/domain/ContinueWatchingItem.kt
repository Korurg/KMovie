package com.github.korurg.feature.home.domain
import com.github.korurg.shared.media.MediaType

/**
 * One card of the "continue watching" rail.
 *
 * [tmdbPosterPath] is filled when the torrent behind the resume point is linked to a
 * TMDB title. The poster is served from the on-disk cache, so it shows even when the
 * TMDB API is off or unreachable; a torrent that was never linked to a title has no
 * path to try, and the card falls back to the Jackett release title and its quality
 * badge.
 */
data class ContinueWatchingItem(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Position seconds. */
    val positionSeconds: Int,
    /** Duration seconds. */
    val durationSeconds: Int,
    /** Whether finished. */
    val finished: Boolean,
    /** Release or torrent title, used when no TMDB title is linked. */
    val title: String,
    /** Tracker. */
    val tracker: String?,
    /** Quality. */
    val quality: String?,
    /** TMDB title. */
    val tmdbTitle: String?,
    val tmdbPosterPath: String?,
    /** Last watched at. */
    val lastWatchedAt: Long,
    /**
     * Whether the title behind the resume point is a series.
     *
     * A resume note carries it so the card it opens knows where to look for episodes
     * before any metadata arrives; a film simply has none.
     */
    val mediaType: MediaType = MediaType.MOVIE,
    /** Season and episode the user stopped at, parsed from the file name; null for a film. */
    val season: Int? = null,
    /** Episode. */
    val episode: Int? = null,
)
