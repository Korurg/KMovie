package com.github.korurg.torrserver

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.torrserver.api.response.TorrentStatus
import com.github.korurg.torrserver.api.response.pickVideo
import com.github.korurg.torrserver.exception.TorrServerUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Adds a search result to TorrServer and records it in the database.
 *
 * The release row is written before the server is touched: it describes what the
 * user picked and is worth keeping even if TorrServer is down. The torrent row and
 * the link appear only after `add` answers, because the infohash is the identity
 * and its title comes from the server.
 *
 * `save_to_db = true` puts the torrent into the library, where the torrents screen
 * sees it and its disk cache survives restarts.
 */
class TorrentAddService(
    private val client: TorrServerClient,
    private val repository: ReleaseTorrentRepository,
) {
    private val _inProgress = MutableStateFlow<Set<String>>(emptySet())

    /** Keys of results that are being added right now. */
    val inProgress: StateFlow<Set<String>> = _inProgress.asStateFlow()

    fun isAdding(key: String): Boolean = key in _inProgress.value

    /**
     * Adds the torrent, waits for magnet metadata and picks the video file by
     * extension and size (the file id can never be guessed — docs/torrserver.md, 3.4).
     */
    suspend fun addAndResolve(result: SearchResult): AddTorrentResult {
        val link = result.torrentLink
            ?: return AddTorrentResult.Failed("noTorrentLink")
        if (isAdding(link)) return AddTorrentResult.Failed("torrServerAddInProgress")
        _inProgress.value += link
        try {
            // Written first: the release is what the user chose, and it survives a
            // failed add so the history is not lost.
            val release = storeRelease(result, link)

            val added = try {
                client.add(link, result.title, result.categoryKey(), saveToDb = true)
            } catch (e: TorrServerUnavailableException) {
                logger.warn(e) { "torrserver: unavailable while adding" }
                return AddTorrentResult.Failed("torrServerUnavailable")
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: add failed" }
                return AddTorrentResult.Failed("torrServerAddFailed")
            }
            storeTorrent(release, added)

            val files = try {
                client.awaitFiles(added.hash)
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: metadata wait failed" }
                null
            } ?: return AddTorrentResult.NoVideo(added)
            val video = files.pickVideo() ?: return AddTorrentResult.NoVideo(added)
            return AddTorrentResult.Ready(added, video, client.playUrl(added.hash, video.id))
        } finally {
            _inProgress.value -= link
        }
    }

    /**
     * Adds a magnet typed by hand: there is no Jackett release behind it, so only
     * the torrent row is stored, without a link to a release.
     */
    suspend fun addManual(link: String, title: String?): AddTorrentResult {
        if (isAdding(link)) return AddTorrentResult.Failed("torrServerAddInProgress")
        _inProgress.value += link
        try {
            val added = try {
                client.add(link, title, category = null, saveToDb = true)
            } catch (e: TorrServerUnavailableException) {
                logger.warn(e) { "torrserver: unavailable while adding" }
                return AddTorrentResult.Failed("torrServerUnavailable")
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: add failed" }
                return AddTorrentResult.Failed("torrServerAddFailed")
            }
            storeTorrent(release = null, status = added)
            val files = try {
                client.awaitFiles(added.hash)
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: metadata wait failed" }
                null
            } ?: return AddTorrentResult.NoVideo(added)
            val video = files.pickVideo() ?: return AddTorrentResult.NoVideo(added)
            return AddTorrentResult.Ready(added, video, client.playUrl(added.hash, video.id))
        } finally {
            _inProgress.value -= link
        }
    }

    private suspend fun storeRelease(result: SearchResult, link: String): JackettRelease? =
        withContext(Dispatchers.IO) {
            runCatching {
                repository.saveRelease(
                    releaseKey = link,
                    title = result.title.orEmpty(),
                    tracker = result.tracker,
                    category = result.categoryKey(),
                    sizeBytes = result.size,
                    quality = result.quality.name,
                    seeders = result.seeders?.toInt(),
                    peers = result.peers?.toInt(),
                    publishedAt = result.publishDate,
                    releaseLink = link,
                )
            }
                .onFailure { logger.warn(it) { "database: cannot store release" } }
                .getOrNull()
        }

    private suspend fun storeTorrent(release: JackettRelease?, status: TorrentStatus) =
        withContext(Dispatchers.IO) {
            runCatching {
                val torrent = repository.saveTorrent(
                    hash = status.hash,
                    title = status.displayTitle,
                    category = status.category.takeIf { it.isNotBlank() },
                    sizeBytes = status.torrentSize.takeIf { it > 0 },
                    poster = status.poster.takeIf { it.isNotBlank() },
                    addedAt = status.timestamp.takeIf { it > 0 },
                )
                if (release != null) repository.link(release, torrent)
            }.onFailure { logger.warn(it) { "database: cannot store torrent" } }
        }
}

/** TorrServer category from the first digit of the Torznab group. */
fun SearchResult.categoryKey(): String? = when (categories.firstOrNull()?.toIntOrNull()?.div(1000)) {
    2 -> "movie"
    5 -> "tv"
    3 -> "audio"
    7 -> "book"
    else -> null
}
