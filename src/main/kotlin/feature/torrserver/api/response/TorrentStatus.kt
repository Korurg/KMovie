package com.github.korurg.feature.torrserver.api.response

import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private val logger = KotlinLogging.logger {}

/** Torrent status from `POST /torrents` (`state.TorrentStatus` on the server). */
@Serializable
data class TorrentStatus(
    /** Title. */
    val title: String = "",
    /** Name. */
    val name: String = "",
    /** Category. */
    val category: String = "",
    /** Poster. */
    val poster: String = "",
    /** Hash. */
    val hash: String = "",
    /** Stat. */
    val stat: Int = 0,
    /** Stat string. */
    @SerialName("stat_string") val statString: String = "",
    /** Timestamp. */
    val timestamp: Long = 0,
    /** Torrent size. */
    @SerialName("torrent_size") val torrentSize: Long = 0,
    /** Loaded size. */
    @SerialName("loaded_size") val loadedSize: Long = 0,
    /** Preloaded bytes. */
    @SerialName("preloaded_bytes") val preloadedBytes: Long = 0,
    /** Preload size. */
    @SerialName("preload_size") val preloadSize: Long = 0,
    /** Download speed. */
    @SerialName("download_speed") val downloadSpeed: Double = 0.0,
    /** Upload speed. */
    @SerialName("upload_speed") val uploadSpeed: Double = 0.0,
    /** Total peers. */
    @SerialName("total_peers") val totalPeers: Int = 0,
    /** Active peers. */
    @SerialName("active_peers") val activePeers: Int = 0,
    /** Connected seeders. */
    @SerialName("connected_seeders") val connectedSeeders: Int = 0,
    /** Bytes written data. */
    @SerialName("bytes_written_data") val bytesWrittenData: Long = 0,
    /** Bytes read data. */
    @SerialName("bytes_read_data") val bytesReadData: Long = 0,
    /**
     * Free-form field the server uses to keep the file list across an unload.
     * When a torrent is in the library only (`stat = 5`), `file_stats` is absent
     * but this holds `{"TorrServer":{"Files":[...]}}` written by `AddTorrentDB`.
     */
    val data: String = "",
    /** Files. */
    @SerialName("file_stats") val files: List<TorrentFile> = emptyList(),
) {
    /** State. */
    val state: TorrentState get() = TorrentState.of(stat)

    /** Display title. */
    val displayTitle: String get() = title.ifBlank { name }.ifBlank { hash }

    /**
     * Files of an unloaded torrent, decoded from [data].
     *
     * `file_stats` is filled only while the torrent is in memory (`Status()` builds
     * it from `Torrent.Info()`). After the server unloads the torrent, the library
     * copy still carries the list in `data`, which is what lets the UI keep showing
     * files without waking the torrent up.
     */
    val cachedFiles: List<TorrentFile> by lazy {
        if (data.isBlank()) {
            emptyList()
        } else {
            runCatching {
                AppJson.cache.decodeFromString<TorrentDataCache>(data).torrServer.files
            }.onFailure { logger.error(it) { "torrserver: cannot parse the cached file list" } }
                .getOrDefault(emptyList())
        }
    }

    /** Files from memory, falling back to the persisted list. */
    val allFiles: List<TorrentFile>
        get() = files.ifEmpty { cachedFiles }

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
