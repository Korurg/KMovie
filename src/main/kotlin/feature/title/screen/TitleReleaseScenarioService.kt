package com.github.korurg.feature.title.screen

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.title.domain.TitleEpisodePlayback
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleSearchError
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.matchesTorrentHash
import com.github.korurg.feature.title.mapper.toEpisodeFilePlayback
import com.github.korurg.feature.title.mapper.toJackettSort
import com.github.korurg.feature.title.mapper.toReleaseSort
import com.github.korurg.feature.title.mapper.toTitleReleaseResponse
import com.github.korurg.feature.title.mapper.toTitleWatchOutcome
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.error.JackettAllUnavailableException
import com.github.korurg.shared.error.JackettNotConfiguredException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/** Release search, watching and dubbing operations of the title screen. */
class TitleReleaseScenarioService internal constructor(
    private val search: SearchService,
    private val recommender: ReleaseRecommenderService,
    private val watchRelease: WatchReleaseService,
    private val audio: AudioService,
    private val torrServer: TorrServerService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resultsByKey = ConcurrentHashMap<String, SearchResult>()

    suspend fun search(query: TitleSearchQuery): TitleSearchOutcome {
        val sort = query.sort.toJackettSort()
        return runCatchingCancellable {
            val response = search.search(
                query = query.query,
                filters = SearchFilters(
                    category = query.category,
                    voice = query.voice,
                    quality = query.quality,
                    season = query.season,
                ),
                sort = sort,
                descending = query.descending,
                generation = query.generation,
            )
            val profile = recommender.profile(
                monitorSize = query.monitorSize,
                targetSeason = query.targetSeason,
                titleId = query.storedTitleId,
            )
            val ranking = recommender.rank(
                results = response.items,
                sort = query.sort.toReleaseSort(),
                descending = query.descending,
                profile = profile,
            )
            resultsByKey.clear()
            response.items.forEach { resultsByKey[it.key] = it }
            TitleSearchOutcome.Success(
                response = response.toTitleReleaseResponse(ranking.ordered),
                responseSeason = query.targetSeason,
                evaluations = ranking.evaluations,
                bestKey = ranking.bestKey,
            )
        }.getOrElse { error ->
            when (error) {
                is JackettNotConfiguredException -> TitleSearchOutcome.Failure(TitleSearchError.CONFIGURE_JACKETT)

                is JackettAllUnavailableException -> TitleSearchOutcome.Failure(TitleSearchError.JACKETT_UNAVAILABLE)

                else -> {
                    logger.error(error) { "jackett: release search failed unexpectedly" }
                    TitleSearchOutcome.Failure(TitleSearchError.FAILED)
                }
            }
        }
    }

    suspend fun watch(
        releaseKey: String,
        titleId: Long?,
        continued: EpisodeRef?,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int? = null,
    ): TitleWatchOutcome {
        val result = resultsByKey[releaseKey] ?: return TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED)
        return runCatchingCancellable {
            watchRelease.watch(
                result = result,
                titleId = titleId,
                continued = continued,
                pickAudio = pickAudio,
                seasonNumber = seasonNumber,
            ).toTitleWatchOutcome()
        }
            .onFailure { logger.error(it) { "library: watch failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED))
    }

    suspend fun watchEpisode(
        releaseKey: String,
        titleId: Long?,
        episode: EpisodeRef,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int? = null,
    ): TitleWatchOutcome {
        val result = resultsByKey[releaseKey] ?: return TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED)
        return runCatchingCancellable {
            watchRelease.watchEpisode(
                result = result,
                titleId = titleId,
                episode = episode,
                pickAudio = pickAudio,
                seasonNumber = seasonNumber,
            ).toTitleWatchOutcome()
        }
            .onFailure { logger.error(it) { "library: watch episode failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED))
    }

    suspend fun audioOptions(releaseKey: String): List<AudioOption> = withContext(ioDispatcher) {
        val result = resultsByKey[releaseKey] ?: return@withContext emptyList()
        runCatchingCancellable { audio.optionsFor(result) }
            .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
            .getOrDefault(emptyList())
    }

    suspend fun rateAudio(releaseKey: String, option: AudioOption, rating: Int): List<AudioOption> =
        withContext(ioDispatcher) {
            val result = resultsByKey[releaseKey] ?: return@withContext emptyList()
            runCatchingCancellable { audio.rate(option, rating) }
                .onFailure { logger.error(it) { "audio: cannot save the audio rating" } }
            runCatchingCancellable { audio.optionsFor(result) }
                .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
                .getOrDefault(emptyList())
        }

    suspend fun playEpisode(
        titleId: Long?,
        episode: TitleEpisodeRow,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ): TitleWatchOutcome {
        val hash = episode.torrentHash ?: return TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED)
        val path = episode.filePath ?: return TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED)
        val release = resultsByKey.values.firstOrNull { it.matchesTorrentHash(hash) }
        // The mapping is the authority on the file; the index is only a hint, but it
        // saves a status round trip when it is known.
        val file = if (episode.fileIndex > 0) {
            TorrentFile(episode.fileIndex, path)
        } else {
            runCatchingCancellable { torrServer.status(hash)?.files?.firstOrNull { it.path == path } }
                .onFailure { error ->
                    if (error.findCause<TorrServerUnavailableException>() != null) {
                        logger.debug(error) { "torrserver: cannot resolve the episode file" }
                    } else {
                        logger.error(error) { "torrserver: cannot resolve the episode file" }
                    }
                }
                .getOrNull() ?: TorrentFile(0, path)
        }
        val episodePlayback = TitleEpisodePlayback(
            torrentHash = hash,
            filePath = path,
            fileId = file.id,
            release = release,
            titleId = titleId,
            seasonNumber = episode.ref.season,
            restartFromBeginning = episode.progress?.watchedToEnd == true,
        )
        return runCatchingCancellable {
            watchRelease.playEpisodeFile(episodePlayback.toEpisodeFilePlayback(), pickAudio).toTitleWatchOutcome()
        }
            .onFailure { logger.error(it) { "library: play episode failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED))
    }
}
