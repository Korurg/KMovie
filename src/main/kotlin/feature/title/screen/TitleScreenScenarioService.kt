package com.github.korurg.feature.title.screen

import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.domain.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleEpisodePlayback
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleSearchError
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.matchesTorrentHash
import com.github.korurg.feature.title.mapper.toCatalog
import com.github.korurg.feature.title.mapper.toEpisodeResumeFile
import com.github.korurg.feature.title.mapper.toEpisodeTarget
import com.github.korurg.feature.title.mapper.toJackettSort
import com.github.korurg.feature.title.mapper.toModel
import com.github.korurg.feature.title.mapper.toReleaseSort
import com.github.korurg.feature.title.mapper.toTitleReleaseResponse
import com.github.korurg.feature.title.mapper.toTmdbSeasons
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.domain.TmdbCatalogUpdate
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
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.ranking.ReleaseRankingPort
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/** Default orchestration of the title card scenarios across its own and integration services. */
class TitleScreenScenarioService internal constructor(
    internal val titleService: TitleService,
    internal val episodes: EpisodeCatalogService,
    internal val catalog: TmdbCatalogService,
    internal val search: SearchService,
    internal val torrServer: TorrServerService,
    internal val collaborators: TitleCardCollaborators,
) {
    private val rankingPort: ReleaseRankingPort get() = collaborators.ranking
    private val watchPort get() = collaborators.watch
    private val audioPort get() = collaborators.audio
    internal val playbackPort get() = collaborators.playback
    private val ioDispatcher: CoroutineDispatcher get() = collaborators.ioDispatcher
    private val resultsByKey = ConcurrentHashMap<String, SearchResult>()
    private val loading = TitleScenarioLoadingService(titleService, catalog, torrServer)

    /** Collection status and favourite mark of [titleId]. */
    suspend fun titleStatus(titleId: Long): TitleStatusState = collaborators.collection.stateOf(titleId)

    /** Saves [status] of [titleId]; `false` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): Boolean =
        collaborators.collection.setStatus(titleId, status) != null

    /** Saves the favourite mark of [titleId]; `false` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): Boolean =
        collaborators.collection.setFavorite(titleId, favorite) != null

    /** The session currently playing, `null` when none. */
    val activePlayback: StateFlow<PlaybackRequest?> get() = playbackPort.active

    /** Keys of releases that are being added to the library right now. */
    val adding: StateFlow<Set<String>> get() = watchPort.inProgress

    /** Emits the refreshed title when stored TMDB details or episodes are updated in the background. */
    val catalogUpdates: Flow<TitleCatalogUpdate>
        get() = merge(
            catalog.updates.map { update -> TitleCatalogUpdate(update.key) },
            episodes.updates.map { update -> TitleCatalogUpdate(update.key) },
        )

    suspend fun load(target: TitleOpenTarget): TitleLoadResult {
        val episodeTarget = target.toEpisodeTarget()
        val resolved = when (episodeTarget) {
            is TitleTarget.Tmdb -> episodeTarget

            is TitleTarget.Release, is TitleTarget.Resume ->
                runCatchingCancellable { titleService.tmdbTargetOf(episodeTarget) }
                    .onFailure { logger.error(it) { "tmdb: cannot resolve the TMDB target" } }
                    .getOrNull()
        }
        val (details, detailsError) = loading.loadDetails(resolved)
        val stored = titleService.ensureTitle(episodeTarget, details)
        val card = TitleCardBuilder.build(episodeTarget, details).toModel()
        if (stored != null && details != null && titleService.isReleaseBorn(stored)) {
            titleService.attachMetadata(stored, details)
        }
        var catalog = details?.seasons.orEmpty().toCatalog()
        var episodesModel = TitleEpisodesModel.EMPTY
        var torrents: List<TitleTorrent> = emptyList()
        var resumeFileIndex = 0
        if (stored != null) {
            torrents = titleService.torrentsOf(stored.id)
            // Seasons and episode names come from the database first; only a season
            // without stored episodes waits for TMDB, the rest refreshes in background.
            val seasons = episodes.prepareCatalog(stored.id, details)
            val files = loading.filesOf(stored.id)
            val block = episodes.block(stored.id, seasons, files, card.resumeFile?.toEpisodeResumeFile())
            episodesModel = block.toModel()
            catalog = seasons.toCatalog()
            resumeFileIndex = loading.resolveResumeFileIndex(card.resumeFile)
        }
        val titleStatus = stored?.let { collaborators.collection.stateOf(it.id) }
        return TitleLoadResult(
            storedTitleId = stored?.id,
            card = card,
            episodes = episodesModel,
            torrents = torrents,
            detailsError = detailsError,
            catalogKey = resolved?.let { TmdbCatalogUpdate(it.type, it.id).key },
            catalog = catalog,
            resumeFileIndex = resumeFileIndex,
            status = titleStatus?.status,
            favorite = titleStatus?.favorite == true,
        )
    }

    suspend fun reload(
        titleId: Long,
        catalog: TitleCatalog,
        resumeFile: TitleCardModel.ResumeFile?,
        includeResumeFile: Boolean,
    ): TitleReloadResult {
        val files = loading.filesOf(titleId)
        val resume = if (includeResumeFile) resumeFile?.toEpisodeResumeFile() else null
        val block = episodes.block(titleId, catalog.toTmdbSeasons(), files, resume)
        val torrents = titleService.torrentsOf(titleId)
        return TitleReloadResult(episodes = block.toModel(), torrents = torrents)
    }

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
            val profile = rankingPort.profile(
                monitorSize = query.monitorSize,
                targetSeason = query.targetSeason,
                titleId = query.storedTitleId,
            )
            val ranking = rankingPort.rank(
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
        return runCatchingCancellable { watchPort.watch(result, titleId, continued, pickAudio, seasonNumber) }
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
        return runCatchingCancellable { watchPort.watchEpisode(result, titleId, episode, pickAudio, seasonNumber) }
            .onFailure { logger.error(it) { "library: watch episode failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED))
    }

    suspend fun audioOptions(releaseKey: String): List<AudioOption> = withContext(ioDispatcher) {
        val result = resultsByKey[releaseKey] ?: return@withContext emptyList()
        runCatchingCancellable { audioPort.optionsFor(result) }
            .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
            .getOrDefault(emptyList())
    }

    suspend fun rateAudio(releaseKey: String, option: AudioOption, rating: Int): List<AudioOption> =
        withContext(ioDispatcher) {
            val result = resultsByKey[releaseKey] ?: return@withContext emptyList()
            runCatchingCancellable { audioPort.rate(option, rating) }
                .onFailure { logger.error(it) { "audio: cannot save the audio rating" } }
            runCatchingCancellable { audioPort.optionsFor(result) }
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
        val playback = TitleEpisodePlayback(
            torrentHash = hash,
            filePath = path,
            fileId = file.id,
            release = release,
            titleId = titleId,
            seasonNumber = episode.ref.season,
            restartFromBeginning = episode.progress?.watchedToEnd == true,
        )
        return runCatchingCancellable { watchPort.playEpisodeFile(playback, pickAudio) }
            .onFailure { logger.error(it) { "library: play episode failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed(TitleWatchFailure.UNEXPECTED))
    }
}
