package com.github.korurg.feature.torrserver

import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.feature.torrserver.mapper.toSnapshot
import com.github.korurg.shared.torrent.TorrentFile

/** Torrent operations over TorrServer's HTTP API, returning domain snapshots. */
class TorrServerApiService(private val client: TorrServerClient) {
    /** Torrent status by hash, or `null` when the server does not know it. */
    suspend fun status(hash: String): TorrentSnapshot? = client.status(hash)?.toSnapshot()

    /** All torrents known to the server. */
    suspend fun list(): List<TorrentSnapshot> = client.list().map { it.toSnapshot() }

    /** Adds a torrent and returns its snapshot. */
    suspend fun addTorrent(
        link: String,
        title: String? = null,
        category: String? = null,
        saveToDb: Boolean = true,
    ): TorrentSnapshot = client.add(link, title, category, saveToDb).toSnapshot()

    /** Waits for magnet metadata and returns the file list, or `null` when it never arrives. */
    suspend fun awaitFiles(hash: String): List<TorrentFile>? = client.awaitFiles(hash)

    /** Stable stream URL for a player: `/play/{hash}/{id}`. */
    fun playUrl(hash: String, fileId: Int): String = client.playUrl(hash, fileId)

    /** Deletes the torrent from the server library and its disk cache. */
    suspend fun remove(hash: String) = client.remove(hash)

    /** Unloads the torrent from memory, keeping it in the library and on disk. */
    suspend fun drop(hash: String) = client.drop(hash)
}
