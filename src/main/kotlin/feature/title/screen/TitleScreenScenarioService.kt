package com.github.korurg.feature.title.screen

import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.domain.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.feature.title.TitleScenarioSourcesService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.domain.TitleAudioPort
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadError
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitlePlaybackPort
import com.github.korurg.feature.title.domain.TitleRankingPort
import com.github.korurg.feature.title.domain.TitleRankingRequest
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleScenarioPorts
import com.github.korurg.feature.title.domain.TitleSearchError
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.TitleWatchPort
import com.github.korurg.feature.title.mapper.toCatalog
import com.github.korurg.feature.title.mapper.toEpisodeResumeFile
import com.github.korurg.feature.title.mapper.toEpisodeTarget
import com.github.korurg.feature.title.mapper.toJackettSort
import com.github.korurg.feature.title.mapper.toModel
import com.github.korurg.feature.title.mapper.toTitleReleaseResponse
import com.github.korurg.feature.title.mapper.toTmdbSeasons
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.domain.TmdbCatalogUpdate
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.torrserver.TorrServerApiService
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/** Default orchestration of the title card scenarios across its own and integration services. */
class TitleScreenScenarioService(
    private val sources: TitleScenarioSourcesService,
    private val ports: TitleScenarioPorts,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val titleService: TitleService get() = sources.titleService
    private val episodes: EpisodeCatalogService get() = sources.episodes
    private val catalog: TmdbCatalogService get() = sources.catalog
    private val search: SearchService get() = sources.search
    private val torrServer: TorrServerApiService get() = sources.torrServer
    private val rankingPort: TitleRankingPort get() = ports.ranking
    private val watchPort: TitleWatchPort get() = ports.watch
    private val audioPort: TitleAudioPort get() = ports.audio
    private val playbackPort: TitlePlaybackPort get() = ports.playback

    private val resultsByKey = ConcurrentHashMap<String, SearchResult>()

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
        val (details, detailsError) = loadDetails(resolved)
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
            val files = filesOf(stored.id)
            val block = episodes.block(stored.id, seasons, files, card.resumeFile?.toEpisodeResumeFile())
            episodesModel = block.toModel()
            catalog = seasons.toCatalog()
            resumeFileIndex = resolveResumeFileIndex(card.resumeFile)
        }
        val titleStatus = stored?.let { sources.status.stateOf(it.id) }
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

    private suspend fun loadDetails(resolved: TitleTarget.Tmdb?): Pair<TmdbTitleDetails?, TitleLoadError?> {
        if (resolved == null) return null to null
        var details: TmdbTitleDetails? = null
        var error: TitleLoadError? = null
        runCatchingCancellable { catalog.details(resolved.type, resolved.id, titleService.language) }
            .onSuccess { details = it }
            .onFailure { failure ->
                when {
                    failure.javaClass.simpleName == "TmdbUnreachableException" -> {
                        logger.warn(failure) {
                            "tmdb: cannot load details for ${resolved.type.apiValue}/${resolved.id.value}"
                        }
                        error = TitleLoadError.TMDB_UNREACHABLE
                    }

                    failure.javaClass.simpleName == "TmdbAuthException" && !catalog.available -> {
                        logger.debug { "tmdb: details are not loaded, the integration is not configured" }
                    }

                    else -> {
                        logger.error(failure) {
                            "tmdb: details request failed for ${resolved.type.apiValue}/${resolved.id.value}"
                        }
                        error = TitleLoadError.TMDB_DETAILS_FAILED
                    }
                }
            }
        return details to error
    }

    suspend fun reload(
        titleId: Long,
        catalog: TitleCatalog,
        resumeFile: TitleCardModel.ResumeFile?,
        includeResumeFile: Boolean,
    ): TitleReloadResult {
        val files = filesOf(titleId)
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
            val ranking = rankingPort.rank(
                TitleRankingRequest(
                    results = response.items,
                    sort = query.sort,
                    descending = query.descending,
                    monitorSize = query.monitorSize,
                    targetSeason = query.targetSeason,
                    titleId = query.storedTitleId,
                ),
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
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ): TitleWatchOutcome {
        val result = resultsByKey[releaseKey] ?: return TitleWatchOutcome.Failed("torrServerAddFailed")
        return runCatchingCancellable { watchPort.watch(result, titleId, continued, pickAudio) }
            .onFailure { logger.error(it) { "library: watch failed unexpectedly" } }
            .getOrDefault(TitleWatchOutcome.Failed("torrServerAddFailed"))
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

    suspend fun playEpisode(titleId: Long?, episode: TitleEpisodeRow) {
        val hash = episode.torrentHash ?: return
        val path = episode.filePath ?: return
        // The mapping is the authority on the file; the index is only a hint, but it
        // saves a status round trip when it is known.
        val file = if (episode.fileIndex > 0) {
            TorrentFile(episode.fileIndex, path)
        } else {
            runCatchingCancellable { torrServer.status(hash)?.files?.firstOrNull { it.path == path } }
                .onFailure { error ->
                    if (error.javaClass.simpleName == "TorrServerUnavailableException") {
                        logger.debug(error) { "torrserver: cannot resolve the episode file" }
                    } else {
                        logger.error(error) { "torrserver: cannot resolve the episode file" }
                    }
                }
                .getOrNull() ?: TorrentFile(0, path)
        }
        playbackPort.play(
            PlaybackRequest(
                torrentHash = hash,
                filePath = path,
                fileIndex = file.id,
                fallbackFile = file,
                titleId = titleId,
                restartFromBeginning = episode.progress?.watchedToEnd == true,
            ),
        )
    }

    fun playResume(titleId: Long?, resume: TitleCardModel.ResumeFile?, resumeFileIndex: Int) {
        val file = resume ?: return
        playbackPort.play(
            PlaybackRequest(
                torrentHash = file.torrentHash,
                filePath = file.filePath,
                fileIndex = resumeFileIndex,
                fallbackFile = TorrentFile(resumeFileIndex, file.filePath),
                titleId = titleId,
            ),
        )
    }

    private suspend fun resolveResumeFileIndex(resume: TitleCardModel.ResumeFile?): Int {
        if (resume == null) return 0
        val index = runCatchingCancellable {
            torrServer.status(resume.torrentHash)?.allFiles
                ?.firstOrNull { it.path == resume.filePath }?.id
        }.onFailure { error ->
            if (error.javaClass.simpleName == "TorrServerUnavailableException") {
                logger.debug(error) { "torrserver: cannot resolve the resume file" }
            } else {
                logger.error(error) { "torrserver: cannot resolve the resume file" }
            }
        }.getOrNull() ?: 0
        if (index == 0) {
            logger.debug { "torrserver: resume file not found in torrent" }
        }
        return index
    }

    /**
     * Files TorrServer holds for the title's torrents, keyed by hash.
     *
     * Only the video files are kept: the mapping is about what can be played, and a series
     * pack is mostly subtitles and samples. A torrent that is not in the server yet simply
     * has no entry, which reads as "not downloaded".
     */
    private suspend fun filesOf(titleId: Long): Map<String, List<TorrentFile>> {
        val hashes = titleService.hashesOf(titleId)
        if (hashes.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, List<TorrentFile>>()
        hashes.forEach { hash ->
            val status = runCatchingCancellable { torrServer.status(hash) }
                .onFailure { error ->
                    if (error.javaClass.simpleName == "TorrServerUnavailableException") {
                        logger.debug(error) { "torrserver: cannot read files of torrent" }
                    } else {
                        logger.error(error) { "torrserver: cannot read files of torrent" }
                    }
                }
                .getOrNull()
            if (status == null) {
                logger.debug { "torrserver: torrent is not loaded" }
            }
            val files = status?.files.orEmpty()
            // The parser needs the whole list, including samples: skipping a small video
            // is what leaves an episode without a file.
            if (files.isNotEmpty()) result[hash] = files
        }
        return result
    }
}
