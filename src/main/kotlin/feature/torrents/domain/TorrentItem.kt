package com.github.korurg.feature.torrents.domain

import com.github.korurg.shared.torrent.TorrentFile

/** One torrent row shown on the torrents screen. */
data class TorrentItem(
    /** Torrent hash. */
    val hash: String,
    /** Title reported by the server. */
    val title: String,
    /** Name reported by the server. */
    val name: String,
    /** Category. */
    val category: String,
    /** Poster path. */
    val poster: String,
    /** Added timestamp. */
    val timestamp: Long,
    /** Torrent size. */
    val torrentSize: Long,
    /** Loaded size. */
    val loadedSize: Long,
    /** Preloaded bytes. */
    val preloadedBytes: Long,
    /** Download speed. */
    val downloadSpeed: Double,
    /** Upload speed. */
    val uploadSpeed: Double,
    /** Torrent state. */
    val state: TorrentItemState,
    /** Files from memory. */
    val files: List<TorrentFile>,
    /** Files from memory, falling back to the persisted list. */
    val allFiles: List<TorrentFile>,
    /** Human-readable state label reported by the server. */
    val statString: String = "",
    /** Connected seeders. */
    val connectedSeeders: Int = 0,
    /** Active peers. */
    val activePeers: Int = 0,
    /** Magnet link for copying. */
    val magnetLink: String? = null,
) {
    /** Display title. */
    val displayTitle: String get() = title.ifBlank { name }.ifBlank { hash }

    /** Share of downloaded data; `null` when the torrent size is still unknown. */
    val progress: Float?
        get() {
            val done = if (loadedSize > 0) loadedSize else preloadedBytes
            return when {
                torrentSize <= 0 || done <= 0 -> null
                else -> (done.toDouble() / torrentSize).toFloat().coerceIn(0f, 1f)
            }
        }

    /** Bytes TorrServer already put into the cache for this torrent. */
    val cachedBytes: Long get() = maxOf(preloadedBytes, loadedSize)

    /** Age of the torrent in the library, in seconds. */
    fun ageSeconds(nowSeconds: Long): Long = (nowSeconds - timestamp).coerceAtLeast(0)
}
