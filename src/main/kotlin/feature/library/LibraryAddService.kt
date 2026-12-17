package com.github.korurg.feature.library

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.feature.jackett.categoryKey
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.feature.torrserver.domain.InProgress
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import com.github.korurg.shared.video.VideoQuality
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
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
class LibraryAddService(
    private val client: TorrServerClient,
    private val repository: ReleaseTorrentRepository,
    /** Links a just-added release to the title it was picked for. */
    private val linkTitle: suspend (TitleRecord, ReleaseRecord) -> Unit = { _, _ -> },
) {
    private val pending = InProgress()

    /** Keys of results that are being added right now. */
    val inProgress: StateFlow<Set<String>> = pending.keys

    fun isAdding(key: String): Boolean = key in pending

    /**
     * Adds the torrent, waits for magnet metadata and picks the video file by
     * extension and size (the file id can never be guessed — раздел «Ожидание метаданных
     * и выбор файла» в docs/torrserver.md).
     *
     * [title] is the library title the release is watched for; when it is set, the
     * release is joined to it, which is what lets a card show its releases later.
     * A film watched from a plain Jackett result has none, and gains the link only
     * through its own card.
     *
     * [pick] chooses which file of the torrent starts playing. The default is the
     * largest video, which is right for a film and wrong for a series: a season pack
     * holds every episode and the largest one is an arbitrary episode, so the card
     * passes a picker that finds the file of the episode the series continues at.
     */
    suspend fun addAndResolve(
        result: SearchResult,
        title: TitleRecord? = null,
        pick: suspend (TorrentStatus, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): AddTorrentResult {
        val link = result.torrentLink
            ?: return AddTorrentResult.Failed("noTorrentLink")
        if (isAdding(link)) return AddTorrentResult.Failed("torrServerAddInProgress")
        pending.add(link)
        try {
            // Written first: the release is what the user chose, and it survives a
            // failed add so the history is not lost.
            val release = storeRelease(result, link)
            // The card passes its stored title, so the release is linked to it when
            // the add succeeds; a plain search result passes none.
            if (release != null && title != null) {
                runCatching { linkTitle(title, release) }
                    .onFailure { logger.warn(it) { "database: cannot link release to title" } }
            }

            val added = try {
                client.add(link, result.title, result.categoryKey(), saveToDb = true)
            } catch (e: CancellationException) {
                throw e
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: metadata wait failed" }
                null
            } ?: return AddTorrentResult.NoVideo(added)
            val video = pick(added, files) ?: return AddTorrentResult.NoVideo(added)
            return AddTorrentResult.Ready(added, video, client.playUrl(added.hash, video.id))
        } finally {
            pending.remove(link)
        }
    }

    /**
     * Adds a magnet typed by hand: there is no Jackett release behind it, so only
     * the torrent row is stored, without a link to a release.
     */
    suspend fun addManual(
        link: String,
        title: String?,
        pick: suspend (TorrentStatus, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): AddTorrentResult {
        if (isAdding(link)) return AddTorrentResult.Failed("torrServerAddInProgress")
        pending.add(link)
        try {
            val added = try {
                client.add(link, title, category = null, saveToDb = true)
            } catch (e: CancellationException) {
                throw e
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.warn(e) { "torrserver: metadata wait failed" }
                null
            } ?: return AddTorrentResult.NoVideo(added)
            val video = pick(added, files) ?: return AddTorrentResult.NoVideo(added)
            return AddTorrentResult.Ready(added, video, client.playUrl(added.hash, video.id))
        } finally {
            pending.remove(link)
        }
    }

    private suspend fun storeRelease(result: SearchResult, link: String): ReleaseRecord? = withContext(Dispatchers.IO) {
        runCatching {
            repository.saveRelease(
                releaseKey = link,
                title = result.title.orEmpty(),
                tracker = result.tracker,
                category = result.categoryKey(),
                sizeBytes = result.size,
                quality = result.quality.takeIf { it != VideoQuality.UNKNOWN },
                seeders = result.seeders?.toInt(),
                peers = result.peers?.toInt(),
                publishedAt = result.publishDate,
                releaseLink = link,
            )
        }
            .onFailure { logger.warn(it) { "database: cannot store release" } }
            .getOrNull()
    }

    private suspend fun storeTorrent(release: ReleaseRecord?, status: TorrentStatus) = withContext(Dispatchers.IO) {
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
