package com.github.korurg.feature.episodes

import com.github.korurg.feature.episodes.domain.EpisodeCatalogUpdate
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The episode side of a title: its series block, the file Watch starts at, and the
 * catalog names fetched from TMDB.
 *
 * This used to live in `TitleService`, which made the title feature the owner of an
 * episode concern and the file the biggest in the app. The mapping and block building
 * stay here with it; stored catalog freshness is delegated to [EpisodeCatalogRefreshService].
 */
class EpisodeCatalogService(
    private val torrentEpisodes: TorrentEpisodeService,
    private val catalogRefresh: EpisodeCatalogRefreshService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val language: () -> Language,
) {
    /** Emits the title whose stored episode catalog was refreshed in the background. */
    val updates: SharedFlow<EpisodeCatalogUpdate> get() = catalogRefresh.updates

    /** The file the Watch button of a series starts, or `null` when the parser cannot tell. */
    suspend fun startFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        continued: EpisodeRef?,
    ): TorrentFile? = withContext(ioDispatcher) {
        runCatchingCancellable { torrentEpisodes.startFile(titleId, torrentHash, files, continued) }
            .onFailure { logger.error(it) { "episodes: cannot pick the start file for title $titleId" } }
            .getOrNull()
    }

    /** The file of exactly [episode], or `null` when the torrent does not hold it. */
    suspend fun startEpisodeFile(
        titleId: Long,
        torrentHash: String,
        files: List<TorrentFile>,
        episode: EpisodeRef,
    ): TorrentFile? = withContext(ioDispatcher) {
        runCatchingCancellable { torrentEpisodes.startEpisodeFile(titleId, torrentHash, files, episode) }
            .onFailure { logger.error(it) { "episodes: cannot pick the file of episode for title $titleId" } }
            .getOrNull()
    }

    /**
     * Reads the stored seasons, fills missing seasons synchronously and schedules the
     * daily background refresh of the seasons that already have episodes.
     */
    suspend fun prepareCatalog(titleId: Long, details: TmdbTitleDetails?): List<TmdbSeason> =
        catalogRefresh.prepare(titleId, details, language())

    /**
     * The compiled series block of a title; empty for a film.
     *
     * [filesByHash] is the whole file list of every torrent of the title, not only the
     * chosen video: the parser finds the episodes in the pack, and the mapping is
     * written here so the list is usable on the first open, before any playback.
     */
    suspend fun block(
        titleId: Long,
        catalog: List<TmdbSeason>,
        filesByHash: Map<String, List<TorrentFile>>,
        resumeFile: TitleCard.ResumeFile? = null,
    ): TitleEpisodes = withContext(ioDispatcher) {
        filesByHash.forEach { (hash, files) ->
            runCatchingCancellable { torrentEpisodes.mapFiles(titleId, hash, files) }
                .onFailure {
                    logger.error(it) { "database: cannot map files of torrent for title $titleId" }
                }
        }
        torrentEpisodes.seriesBlock(
            titleId = titleId,
            catalog = catalog,
            filesByHash = filesByHash,
            language = language(),
            resumeFile = resumeFile,
        )
    }
}
