package com.github.korurg.feature.episodes

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.EpisodeKey
import com.github.korurg.database.domain.TmdbEpisodeSaveRequest
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The episode side of a title: its series block, the file Watch starts at, and the
 * catalog names fetched from TMDB.
 *
 * This used to live in `TitleService`, which made the title feature the owner of an
 * episode concern and the file the biggest in the app. The mapping and block building
 * stay here with it.
 */
class EpisodeCatalogService(
    private val episodes: EpisodeRepository,
    private val torrentEpisodes: TorrentEpisodeService,
    private val tmdb: TmdbService,
    private val tmdbTitles: TmdbTitleRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val language: () -> Language,
) {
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

    /**
     * The compiled series block of a title; empty for a film.
     *
     * [filesByHash] is the whole file list of every torrent of the title, not only the
     * chosen video: the parser finds the episodes in the pack, and the mapping is
     * written here so the list is usable on the first open, before any playback.
     */
    suspend fun block(
        titleId: Long,
        details: TmdbTitleDetails?,
        filesByHash: Map<String, List<TorrentFile>>,
        resumeFile: TitleCard.ResumeFile? = null,
    ): TitleEpisodes = block(titleId, details?.seasons.orEmpty(), filesByHash, resumeFile)

    /** The series block built from catalog seasons alone, used when details are already loaded. */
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

    /**
     * Fills the normalized TMDB episode tables with the catalog's names and links the
     * application episode rows to them.
     *
     * Names are fetched once per season and stored, so the card shows them offline and
     * a language switch re-reads only what it does not have. Both the episode list and
     * the translations are read once for the whole title: reading them per season and
     * per episode id was a query per episode.
     */
    suspend fun fillNames(titleId: Long, details: TmdbTitleDetails?): Unit = withContext(ioDispatcher) {
        val type = details?.type ?: return@withContext
        if (type != MediaType.TV) return@withContext
        val tmdbId = details.id
        val seasons = details.seasons.filter { it.episodeCount > 0 }
        if (seasons.isEmpty()) return@withContext
        val language = language()
        val tmdbTitleId = runCatching { tmdbTitles.findTitle(type, tmdbId.value)?.id }
            .onFailure { logger.error(it) { "database: cannot read TMDB title $tmdbId" } }
            .getOrNull()
        if (tmdbTitleId == null) {
            logger.warn { "database: TMDB title ${type.apiValue}/$tmdbId is not stored for episodes" }
        }

        val stored = runCatchingCancellable { episodes.episodesOf(titleId) }
            .onFailure { logger.error(it) { "database: cannot read episodes of title $titleId" } }
            .getOrDefault(emptyList())
        val described = runCatchingCancellable { episodes.texts(stored.map { it.id }, language) }
            .onFailure { logger.error(it) { "database: cannot read episode texts of title $titleId" } }
            .getOrDefault(emptyMap())
        val bySeason = stored.groupBy { it.seasonNumber }

        seasons.forEach { season ->
            val rows = bySeason[season.seasonNumber].orEmpty()
            // A season already described in this language is not fetched again. The
            // check is the whole season: the database may hold only the episodes a
            // torrent contained, and a partial list must not look complete.
            val describedCount = rows.count { described[it.id]?.name != null }
            if (rows.isNotEmpty() && describedCount >= season.episodeCount) return@forEach

            val fetched = runCatchingCancellable { tmdb.episodes(type, tmdbId, season.seasonNumber) }
                .onFailure { logger.warn(it) { "tmdb: cannot load season ${season.seasonNumber}" } }
                .getOrDefault(emptyList())
            if (fetched.isEmpty()) return@forEach

            if (tmdbTitleId != null) {
                runCatching {
                    tmdbTitles.saveEpisodes(
                        titleId = tmdbTitleId,
                        seasonNumber = season.seasonNumber,
                        episodes = fetched.map { episode ->
                            TmdbEpisodeSaveRequest(
                                episodeNumber = episode.episodeNumber,
                                airDate = episode.airDate,
                                runtimeMinutes = episode.runtimeMinutes,
                                stillPath = episode.stillPath,
                                language = language,
                                name = episode.name,
                                overview = episode.overview,
                            )
                        },
                    )
                }.onFailure {
                    logger.error(it) { "database: cannot save TMDB episodes for title $titleId" }
                }
            }
            runCatching {
                episodes.saveEpisodes(
                    titleId = titleId,
                    refs = fetched.map {
                        EpisodeKey(season = it.seasonNumber, episode = it.episodeNumber)
                    },
                )
            }.onFailure { logger.error(it) { "database: cannot save episode rows for title $titleId" } }
        }
    }
}
