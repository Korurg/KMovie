package com.github.korurg.torrserver

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.entity.TitleTranslation
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.jackett.categoryKey
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.tmdb.domain.TmdbTitleDetails
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.torrserver.api.response.TorrentFile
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
    /**
     * Stores the TMDB title a release was picked for. The search screen's plain
     * Jackett path does not use it, so the title is optional on [addAndResolve].
     */
    private val tmdbRepository: TmdbRepository,
    /** Language the title's name and description are stored in. */
    private val language: () -> Language,
) {
    private val _inProgress = MutableStateFlow<Set<String>>(emptySet())

    /** Keys of results that are being added right now. */
    val inProgress: StateFlow<Set<String>> = _inProgress.asStateFlow()

    fun isAdding(key: String): Boolean = key in _inProgress.value

    /**
     * Adds the torrent, waits for magnet metadata and picks the video file by
     * extension and size (the file id can never be guessed — docs/torrserver.md, 3.4).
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
        tmdbTitle: TmdbTitleDetails? = null,
        title: com.github.korurg.database.entity.Title? = null,
        pick: suspend (TorrentStatus, List<TorrentFile>) -> TorrentFile? = { _, files ->
            files.pickVideo()
        },
    ): AddTorrentResult {
        val link = result.torrentLink
            ?: return AddTorrentResult.Failed("noTorrentLink")
        if (isAdding(link)) return AddTorrentResult.Failed("torrServerAddInProgress")
        _inProgress.value += link
        try {
            // Written first: the release is what the user chose, and it survives a
            // failed add so the history is not lost.
            val release = storeRelease(result, link)
            // A title picked in TMDB is written here too, and joined to the release:
            // this is the moment the title enters the user's library.
            storeTmdbTitle(tmdbTitle, release, title)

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
            val video = pick(added, files) ?: return AddTorrentResult.NoVideo(added)
            return AddTorrentResult.Ready(added, video, client.playUrl(added.hash, video.id))
        } finally {
            _inProgress.value -= link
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
            val video = pick(added, files) ?: return AddTorrentResult.NoVideo(added)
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

    /**
     * Stores the TMDB title a release was picked for and joins the two. The name and
     * description are written in the current language, so a title watched again after
     * a language switch ends up translated instead of overwritten.
     */
    private suspend fun storeTmdbTitle(
        details: TmdbTitleDetails?,
        release: JackettRelease?,
        title: com.github.korurg.database.entity.Title?,
    ) =
        withContext(Dispatchers.IO) {
            // A release born from the card is linked even with no TMDB details: the
            // card exists on its own, and its releases must come back with it.
            if (release != null && title != null) {
                runCatching { tmdbRepository.linkRelease(title, release) }
                    .onFailure { logger.warn(it) { "database: cannot link release to title" } }
            }
            if (details == null || release == null) return@withContext
            runCatching {
                val title = tmdbRepository.saveTitle(
                    mediaType = details.type,
                    tmdbId = details.id.value,
                    translation = TitleTranslation(
                        language = language(),
                        title = details.title,
                        originalTitle = details.originalTitle,
                        overview = details.overview.takeIf { it.isNotBlank() },
                    ),
                    posterPath = details.posterPath,
                    backdropPath = details.backdropPath,
                    releaseYear = details.releaseYear,
                    voteAverage = details.voteAverage,
                )
                tmdbRepository.linkRelease(title, release)
            }.onFailure { logger.warn(it) { "database: cannot store TMDB title" } }
        }
}
