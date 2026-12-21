package com.github.korurg.feature.episodes

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.tmdb.TmdbEpisodeRecord
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSeasonRecord
import com.github.korurg.feature.episodes.domain.EpisodeCatalogUpdate
import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbApiException
import com.github.korurg.feature.tmdb.exception.TmdbAuthException
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Keeps the normalized TMDB episode tables fresh while a series card is open.
 *
 * A season with no stored episodes is fetched synchronously; a stored season is
 * refreshed in the background when the daily refresh is due or the requested language
 * is missing. After a background refresh saves new episodes, [updates] emits the
 * title's key so an open card can reload its block. TMDB failures keep the stored
 * block usable.
 */
class EpisodeCatalogRefreshService(
    private val episodes: EpisodeRepository,
    private val tmdb: TmdbService,
    private val tmdbTitles: TmdbTitleRepository,
    private val refreshService: TmdbCatalogRefreshService,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _updates = MutableSharedFlow<EpisodeCatalogUpdate>(extraBufferCapacity = 16)

    /** Emits the title whose stored episode catalog was refreshed in the background. */
    val updates: SharedFlow<EpisodeCatalogUpdate> = _updates.asSharedFlow()

    private val refreshLock = Any()
    private val refreshing = mutableSetOf<String>()

    /** Reads the stored seasons, fills missing seasons synchronously and schedules due refreshes. */
    suspend fun prepare(titleId: Long, details: TmdbTitleDetails?, language: Language): List<TmdbSeason> =
        withContext(ioDispatcher) {
            val type = details?.type ?: return@withContext emptyList()
            if (type != MediaType.TV) return@withContext emptyList()
            val tmdbId = details.id
            val lookup = runCatching { tmdbTitles.findTitle(type, tmdbId.value) }
                .onFailure { logger.error(it) { "database: cannot read TMDB title $tmdbId" } }
            val tmdbTitle = lookup.getOrNull()
            if (lookup.isSuccess && tmdbTitle == null) {
                logger.warn { "database: TMDB title ${type.apiValue}/$tmdbId is not stored for episodes" }
            }
            val tmdbTitleId = tmdbTitle?.id ?: return@withContext details.seasons
            val storedSeasons = readSeasons(tmdbTitleId, language)
            val seasons = storedSeasons.ifEmpty { details.seasons }
            if (seasons.isEmpty()) return@withContext seasons
            val existing = readEpisodeNumbers(titleId)
            var fetched = false
            seasons.filter { it.episodeCount > 0 }.forEach { season ->
                val target = SeasonTarget(
                    titleId = titleId,
                    tmdbTitleId = tmdbTitleId,
                    type = type,
                    tmdbId = tmdbId,
                    seasonNumber = season.seasonNumber,
                    language = language,
                )
                if (syncSeason(target, existing[season.seasonNumber].orEmpty())) {
                    fetched = true
                }
            }
            if (fetched) readSeasons(tmdbTitleId, language).ifEmpty { seasons } else seasons
        }

    private suspend fun syncSeason(target: SeasonTarget, existingNumbers: Set<Int>): Boolean {
        val stored = readStoredEpisodes(target)
        if (stored.isEmpty()) {
            return if (tmdb.available) fetchAndSave(target) else false
        }
        val missing = stored.map { it.episodeNumber }.filter { it !in existingNumbers }
        if (missing.isNotEmpty()) {
            linkEpisodes(target, missing)
        }
        val due = refreshService.isDue(stored.maxOf { it.updatedAt })
        if (tmdb.available && (due || stored.any { !it.translated })) {
            refreshInBackground(target)
        }
        return false
    }

    private fun refreshInBackground(target: SeasonTarget) {
        val key = "${target.titleId}:${target.seasonNumber}:${target.language.storageCode}"
        synchronized(refreshLock) {
            if (!refreshing.add(key)) return
        }
        scope.launch {
            var updated = false
            try {
                updated = fetchAndSave(target)
            } finally {
                synchronized(refreshLock) { refreshing.remove(key) }
            }
            if (updated) {
                _updates.tryEmit(EpisodeCatalogUpdate("${target.type.apiValue}:${target.tmdbId.value}"))
            }
        }
    }

    private suspend fun fetchAndSave(target: SeasonTarget): Boolean {
        val fetched = runCatchingCancellable { tmdb.episodes(target.type, target.tmdbId, target.seasonNumber) }
            .onFailure { error -> logTmdbFailure(target, error) }
            .getOrNull()
        if (fetched.isNullOrEmpty()) return false
        val now = refreshService.currentTimeMillis()
        val saved = runCatching {
            tmdbTitles.saveEpisodes(
                titleId = target.tmdbTitleId,
                seasonNumber = target.seasonNumber,
                episodes = fetched.map { episode ->
                    TmdbEpisodeSaveRequest(
                        episodeNumber = episode.episodeNumber,
                        airDate = episode.airDate,
                        runtimeMinutes = episode.runtimeMinutes,
                        stillPath = episode.stillPath,
                        language = target.language,
                        name = episode.name,
                        overview = episode.overview,
                    )
                },
                now = now,
            )
        }.onFailure {
            logger.error(it) {
                "database: cannot save TMDB episodes for title ${target.titleId} season ${target.seasonNumber}"
            }
        }.isSuccess
        if (!saved) return false
        linkEpisodes(target, fetched.map { it.episodeNumber })
        return true
    }

    private fun linkEpisodes(target: SeasonTarget, numbers: List<Int>) {
        if (numbers.isEmpty()) return
        runCatching {
            episodes.saveEpisodes(
                titleId = target.titleId,
                refs = numbers.map { number -> EpisodeKey(target.seasonNumber, number) },
            )
        }.onFailure { logger.error(it) { "database: cannot save episode rows for title ${target.titleId}" } }
    }

    private fun readSeasons(tmdbTitleId: Long, language: Language): List<TmdbSeason> = runCatching {
        tmdbTitles.seasons(tmdbTitleId, language).map { it.toSeason() }
    }.onFailure {
        logger.error(it) { "database: cannot read TMDB seasons for title $tmdbTitleId" }
    }.getOrDefault(emptyList())

    private fun TmdbSeasonRecord.toSeason(): TmdbSeason = TmdbSeason(
        seasonNumber = seasonNumber,
        name = name ?: "Season $seasonNumber",
        episodeCount = episodeCount,
        airYear = airDate?.take(YEAR_LENGTH)?.toIntOrNull(),
        posterPath = posterPath,
        tmdbSeasonId = tmdbSeasonId,
        airDate = airDate,
        overview = overview,
    )

    private fun readStoredEpisodes(target: SeasonTarget): List<TmdbEpisodeRecord> = runCatching {
        tmdbTitles.episodes(target.tmdbTitleId, target.seasonNumber, target.language)
    }.onFailure {
        logger.error(it) { "database: cannot read TMDB episodes of season ${target.seasonNumber}" }
    }.getOrDefault(emptyList())

    private fun readEpisodeNumbers(titleId: Long): Map<Int, Set<Int>> = runCatching {
        episodes.episodesOf(titleId)
    }.onFailure {
        logger.error(it) { "database: cannot read episodes of title $titleId" }
    }.getOrDefault(emptyList())
        .groupBy { it.seasonNumber }
        .mapValues { (_, rows) -> rows.mapNotNull { it.episodeNumber }.toSet() }

    private fun logTmdbFailure(target: SeasonTarget, error: Throwable) {
        if (
            error is TmdbUnreachableException ||
            error is TmdbAuthException ||
            error is TmdbApiException
        ) {
            logger.warn(error) {
                "tmdb: cannot load episodes of season ${target.seasonNumber} " +
                    "for ${target.type.apiValue}/${target.tmdbId.value}"
            }
        } else {
            logger.error(error) {
                "tmdb: episodes request failed for season ${target.seasonNumber} " +
                    "of ${target.type.apiValue}/${target.tmdbId.value}"
            }
        }
    }

    private data class SeasonTarget(
        val titleId: Long,
        val tmdbTitleId: Long,
        val type: MediaType,
        val tmdbId: TmdbId,
        val seasonNumber: Int,
        val language: Language,
    )

    private companion object {
        const val YEAR_LENGTH = 4
    }
}
