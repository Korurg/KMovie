package com.github.korurg.feature.search.domain

import com.github.korurg.shared.video.VideoQuality

/**
 * One search result in the search feature's own model.
 *
 * Mirrors every field the list, the ranking and the watch pipeline need, so the UI
 * never has to import the Jackett integration model.
 */
data class SearchRelease(
    /** Title. */
    val title: String?,
    /** Size. */
    val size: Long?,
    /** Quality. */
    val quality: VideoQuality,
    /** Categories. */
    val categories: List<String>,
    /** Audio. */
    val audio: List<String>,
    /** Seasons. */
    val seasons: List<Int>,
    /** Seeders. */
    val seeders: Long?,
    /** Peers. */
    val peers: Long?,
    /** Episode count. */
    val episodeCount: Int,
    /** Avg episode seconds. */
    val avgEpisodeSeconds: Long?,
    /** Total seconds. */
    val totalSeconds: Long?,
    /** Magnet or .torrent URL: what gets sent to TorrServer. */
    val link: String? = null,
    /** Magnet uri. */
    val magnetUri: String? = null,
    /** Tracker. */
    val tracker: String? = null,
    /** Publish date. */
    val publishDate: String? = null,
    /** Size name. */
    val sizeName: String? = null,
    /** Original name. */
    val originalName: String? = null,
    /** Release year. */
    val releaseYear: Int? = null,
    /** Video codec. */
    val videoCodec: String? = null,
    /** Resolution. */
    val resolution: String? = null,
    /** Video tracks. */
    val videoTracks: List<SearchMediaTrack> = emptyList(),
    /** Audio tracks. */
    val audioTracks: List<SearchMediaTrack> = emptyList(),
) {
    /** Link suitable for TorrServer: a magnet is preferred over a direct URL. */
    val torrentLink: String?
        get() = magnetUri?.takeIf { it.isNotBlank() } ?: link?.takeIf { it.isNotBlank() }

    /** Stable key for UI state. */
    val key: String
        get() = torrentLink ?: "${title.orEmpty()}|${size ?: 0}|${tracker.orEmpty()}"
}
