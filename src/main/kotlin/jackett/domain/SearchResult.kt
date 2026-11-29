package com.github.korurg.jackett.domain

import kotlinx.serialization.Serializable

/**
 * One search result. Beyond the fields the list needs, it carries what the
 * detail screen and the Watch button require: the TorrServer link, tracker,
 * date and ffprobe media tracks.
 */
data class SearchResult(
    val title: String?,
    val size: Long?,
    val quality: VideoQuality,
    val categories: List<String>,
    val audio: List<String>,
    val seasons: List<Int>,
    val seeders: Long?,
    val peers: Long?,
    val episodeCount: Int,
    val avgEpisodeSeconds: Long?,
    val totalSeconds: Long?,
    /** magnet or .torrent URL: what gets sent to TorrServer. */
    val link: String? = null,
    val magnetUri: String? = null,
    val tracker: String? = null,
    val publishDate: String? = null,
    val sizeName: String? = null,
    val originalName: String? = null,
    val releaseYear: Int? = null,
    val videoCodec: String? = null,
    val resolution: String? = null,
    val videoTracks: List<MediaTrack> = emptyList(),
    val audioTracks: List<MediaTrack> = emptyList(),
) {
    /** Link suitable for TorrServer: a magnet is preferred over a direct URL. */
    val torrentLink: String?
        get() = magnetUri?.takeIf { it.isNotBlank() } ?: link?.takeIf { it.isNotBlank() }

    /** Stable key for UI state. */
    val key: String
        get() = torrentLink ?: "${title.orEmpty()}|${size ?: 0}|${tracker.orEmpty()}"
}

/** A track from the Jackett ffprobe response. */
@Serializable
data class MediaTrack(
    val kind: String,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val channels: Int? = null,
    val durationSeconds: Long? = null,
)
