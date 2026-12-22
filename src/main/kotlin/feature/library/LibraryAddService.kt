package com.github.korurg.feature.library

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TorrentSaveRequest
import com.github.korurg.feature.jackett.domain.categoryKey
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.AddTorrentFailure
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.feature.torrserver.domain.InProgress
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.TorrServerRequestException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import com.github.korurg.shared.video.VideoQuality
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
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
    private val torrServer: TorrServerService,
    private val repository: ReleaseTorrentRepository,
    /** Links a just-added release to the title it was picked for. */
    private val linkTitle: suspend (TitleRecord, ReleaseRecord) -> Unit = { _, _ -> },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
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
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): AddTorrentResult {
        val link = result.torrentLink
            ?: return AddTorrentResult.Failed(AddTorrentFailure.NO_LINK)
        if (isAdding(link)) return AddTorrentResult.Failed(AddTorrentFailure.IN_PROGRESS)
        pending.add(link)
        return try {
            // Written first: the release is what the user chose, and it survives a
            // failed add so the history is not lost.
            val release = storeRelease(result, link)
            // The card passes its stored title, so the release is linked to it when
            // the add succeeds; a plain search result passes none.
            if (release != null && title != null) {
                runCatchingCancellable { linkTitle(title, release) }
                    .onFailure { logger.error(it) { "database: cannot link release to title" } }
            }
            resolveAdded(link, result, release, pick)
        } finally {
            pending.remove(link)
        }
    }

    private suspend fun resolveAdded(
        link: String,
        result: SearchResult,
        release: ReleaseRecord?,
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?,
    ): AddTorrentResult {
        val added = addTorrent(link, result.title, result.categoryKey()).getOrElse { error ->
            return failureFor("torrserver: add failed", error)
        }
        storeTorrent(release, added)
        return finish(added, pick)
    }

    /**
     * Adds a magnet typed by hand: there is no Jackett release behind it, so only
     * the torrent row is stored, without a link to a release.
     */
    suspend fun addManual(
        link: String,
        title: String?,
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): AddTorrentResult {
        if (isAdding(link)) return AddTorrentResult.Failed(AddTorrentFailure.IN_PROGRESS)
        pending.add(link)
        return try {
            val added = addTorrent(link, title, null).getOrElse { error ->
                return failureFor("torrserver: add failed", error)
            }
            storeTorrent(release = null, status = added)
            finish(added, pick)
        } finally {
            pending.remove(link)
        }
    }

    private suspend fun addTorrent(link: String, title: String?, category: String?): Result<TorrentSnapshot> =
        runCatchingCancellable { torrServer.addTorrent(link, title, category, saveToDb = true) }

    private suspend fun finish(
        added: TorrentSnapshot,
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?,
    ): AddTorrentResult {
        val files = runCatchingCancellable { torrServer.awaitFiles(added.hash) }
            .onFailure { error ->
                if (error.findCause<TorrServerUnavailableException>() != null ||
                    error.findCause<TorrServerRequestException>() != null
                ) {
                    logger.warn(error) { "torrserver: metadata wait failed" }
                } else {
                    logger.error(error) { "torrserver: metadata wait failed unexpectedly" }
                }
            }
            .getOrNull()
        val video = files?.let { pick(added, it) }
        return if (video == null) {
            logger.info { "torrserver: torrent added, no video file found" }
            AddTorrentResult.NoVideo(added)
        } else {
            logger.info { "torrserver: torrent added and ready (file id ${video.id})" }
            AddTorrentResult.Ready(added, video, torrServer.playUrl(added.hash, video.id))
        }
    }

    private fun failureFor(message: String, error: Throwable): AddTorrentResult = when {
        error.findCause<TorrServerUnavailableException>() != null -> {
            logger.warn(error) { "torrserver: unavailable while adding" }
            AddTorrentResult.Failed(AddTorrentFailure.SERVER_UNAVAILABLE)
        }

        error.findCause<TorrServerRequestException>() != null -> {
            logger.warn(error) { message }
            AddTorrentResult.Failed(AddTorrentFailure.REQUEST_REJECTED)
        }

        else -> {
            logger.error(error) { message }
            AddTorrentResult.Failed(AddTorrentFailure.UNEXPECTED)
        }
    }

    private suspend fun storeRelease(result: SearchResult, link: String): ReleaseRecord? = withContext(ioDispatcher) {
        runCatching {
            repository.saveRelease(
                ReleaseSaveRequest(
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
                ),
            )
        }
            .onFailure { logger.error(it) { "database: cannot store release" } }
            .getOrNull()
    }

    private suspend fun storeTorrent(release: ReleaseRecord?, status: TorrentSnapshot) = withContext(ioDispatcher) {
        runCatching {
            val torrent = repository.saveTorrent(
                TorrentSaveRequest(
                    hash = status.hash,
                    title = status.displayTitle,
                    category = status.category.takeIf { it.isNotBlank() },
                    sizeBytes = status.torrentSize.takeIf { it > 0 },
                    poster = status.poster.takeIf { it.isNotBlank() },
                    addedAt = status.timestamp.takeIf { it > 0 },
                ),
            )
            if (release != null) repository.link(release, torrent)
        }.onFailure { logger.error(it) { "database: cannot store torrent" } }
    }
}
