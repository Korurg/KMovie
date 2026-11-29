package com.github.korurg.torrserver.api.response

import kotlinx.serialization.Serializable

/**
 * One file inside a torrent.
 *
 * [id] is not a position in the torrent: it is the 1-based index after sorting
 * paths as strings (docs/torrserver.md, 3.4), so it must never be guessed.
 */
@Serializable
data class TorrentFile(
    val id: Int = 0,
    val path: String = "",
    val length: Long = 0,
)

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "ts", "m4v", "mov", "webm", "wmv", "mpg", "mpeg")

/** Picks the video by extension and size, never by [TorrentFile.id]. */
fun List<TorrentFile>.pickVideo(): TorrentFile? =
    filter { it.path.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS }
        .maxByOrNull { it.length }
