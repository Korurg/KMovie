package com.github.korurg.feature.torrserver.domain

import com.github.korurg.shared.torrent.TorrentFile

/** Torrent operations over TorrServer's HTTP API: one port for every feature that uses it. */
interface TorrServerTorrentsPort {
    /** Torrent status by hash, or `null` when the server does not know it. */
    suspend fun status(hash: String): TorrentSnapshot?

    /** All torrents known to the server. */
    suspend fun list(): List<TorrentSnapshot>

    /** Adds a torrent and returns its snapshot. */
    suspend fun addTorrent(
        link: String,
        title: String? = null,
        category: String? = null,
        saveToDb: Boolean = true,
    ): TorrentSnapshot

    /** Waits for magnet metadata and returns the file list, or `null` when it never arrives. */
    suspend fun awaitFiles(hash: String): List<TorrentFile>?

    /** Stable stream URL for a player: `/play/{hash}/{id}`. */
    fun playUrl(hash: String, fileId: Int): String

    /** Deletes the torrent from the server library and its disk cache. */
    suspend fun remove(hash: String)

    /** Unloads the torrent from memory, keeping it in the library and on disk. */
    suspend fun drop(hash: String)
}
