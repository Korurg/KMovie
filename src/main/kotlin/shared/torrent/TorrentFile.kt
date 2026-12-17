package com.github.korurg.shared.torrent

import kotlinx.serialization.Serializable

/**
 * One file inside a torrent.
 *
 * [id] is not a position in the torrent: it is the 1-based index after sorting
 * paths as strings (раздел «Ожидание метаданных и выбор файла» в docs/torrserver.md), so it must never be guessed.
 */
@Serializable
data class TorrentFile(
    val id: Int = 0,
    /** Path. */
    val path: String = "",
    /** Length. */
    val length: Long = 0,
)

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "ts", "m4v", "mov", "webm", "wmv", "mpg", "mpeg")

/** Whether the file is something VLC can play as a movie. */
fun TorrentFile.isVideo(): Boolean = path.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

/** Picks the video by extension and size, never by [TorrentFile.id]. */
fun List<TorrentFile>.pickVideo(): TorrentFile? = filter { it.isVideo() }
    .maxByOrNull { it.length }
