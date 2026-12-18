package com.github.korurg.feature.title.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.korurg.feature.episodes.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.tmdb.ReleaseQuery
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.ui.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

@Composable
internal fun TitleLoadEffects(state: TitlePageState, target: TitleTarget, cardServices: TitleCardServices) {
    // Details are a bonus: a failure leaves the card assembled from the target alone.
    //
    // A card opened from a resume note carries no TMDB id, but its torrent is linked
    // to a title row that already has one — that id is what makes the poster and the
    // episode catalog appear, exactly as the poster did on the home rail.
    LaunchedEffect(target) {
        loadTitleDetails(state, target, cardServices)
    }
    // The stored title: created on open, so the series block and the releases have an
    // owner even before the first Watch, and the release-born path has a row to grow on.
    LaunchedEffect(target, state.details) {
        loadStoredTitle(state, target, cardServices)
    }
}

@Composable
internal fun TitleReleaseEffect(
    state: TitlePageState,
    releaseQuery: ReleaseQuery,
    cardServices: TitleCardServices,
    playServices: TitlePlayServices,
    monitorSize: MonitorSize?,
) {
    val searchTargetSeason = state.episodes.upNext?.ref?.season
    LaunchedEffect(
        releaseQuery.text,
        state.category,
        state.voice,
        state.quality,
        state.season,
        state.sort,
        state.descending,
        state.refreshGeneration,
        state.rankingRevision,
        monitorSize,
        searchTargetSeason,
        state.storedTitleId,
    ) {
        searchReleases(state, releaseQuery, monitorSize, cardServices, playServices)
    }
}

@Composable
internal fun TitlePlaybackEffects(
    state: TitlePageState,
    cardServices: TitleCardServices,
    playServices: TitlePlayServices,
) {
    val playbackNotice by playServices.playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            playServices.playService.consumeNotice()
        }
    }
    // The playhead is stored when VLC exits, so the series block and the next-episode
    // target are reloaded once the active session ends instead of staying on the old
    // season until the card is reopened.
    val activePlayback by playServices.playService.active.collectAsState()
    var wasPlaying by remember { mutableStateOf(activePlayback != null) }
    LaunchedEffect(activePlayback) {
        val playing = activePlayback != null
        if (wasPlaying && !playing) {
            reloadTitle(state, cardServices, includeResumeFile = true)
        }
        wasPlaying = playing
    }
    // The file id is a sorted position and moves with the list, so it is resolved
    // once the torrent is loaded and kept for the hero's resume button.
    val resumeFile = state.card?.resumeFile
    LaunchedEffect(resumeFile) {
        val resume = resumeFile ?: return@LaunchedEffect
        state.resumeFileIndex = runCatchingCancellable {
            cardServices.torrServer.status(resume.torrentHash)?.allFiles
                ?.firstOrNull { it.path == resume.filePath }?.id
        }.onFailure { error ->
            if (error is TorrServerUnavailableException) {
                logger.debug(error) { "torrserver: cannot resolve the resume file" }
            } else {
                logger.error(error) { "torrserver: cannot resolve the resume file" }
            }
        }.getOrNull() ?: 0
        if (state.resumeFileIndex == 0) {
            logger.debug { "torrserver: resume file not found in torrent" }
        }
    }
}

internal fun applyEpisodes(state: TitlePageState, next: TitleEpisodes) {
    state.episodes = next
    val upNext = next.upNext
    // The next episode drives the automatic season filter and the episode list,
    // but an explicit user choice (including "All seasons") is never overridden.
    if (upNext != null && !state.seasonFilterPinned) {
        state.season = upNext.ref.season
    }
    if (!state.seasonListPinned) {
        state.selectedSeason = upNext?.ref?.season
            ?: state.card?.resumeFile?.season
            ?: next.continueWatching?.ref?.season
            ?: next.seasons.firstOrNull()?.season
    }
}

internal suspend fun reloadTitle(state: TitlePageState, cardServices: TitleCardServices, includeResumeFile: Boolean) {
    val storedId = state.storedTitleId ?: return
    val files = filesOf(storedId, cardServices.titleService, cardServices.torrServer)
    val resumeFile = if (includeResumeFile) state.card?.resumeFile else null
    applyEpisodes(state, cardServices.episodeCatalog.block(storedId, state.details, files, resumeFile))
    state.torrents = cardServices.titleService.torrentsOf(storedId)
}

internal fun releaseQueryOf(state: TitlePageState, target: TitleTarget): ReleaseQuery {
    val details = state.details
    return if (details != null) {
        ReleaseQuery(details.title, details.releaseYear)
    } else {
        when (target) {
            is TitleTarget.Tmdb -> ReleaseQuery(target.title, target.releaseYear)
            is TitleTarget.Release -> ReleaseQuery(target.name, target.year)
            is TitleTarget.Resume -> ReleaseQuery(target.name, target.year)
        }
    }
}

private suspend fun loadTitleDetails(state: TitlePageState, target: TitleTarget, services: TitleCardServices) {
    state.detailsLoading = false
    state.detailsError = null
    state.details = null
    if (!services.tmdbService.available) return
    val resolved = when (target) {
        is TitleTarget.Tmdb -> target

        is TitleTarget.Release, is TitleTarget.Resume -> {
            val tmdbId = runCatchingCancellable { services.titleService.tmdbTargetOf(target) }.getOrNull()
            if (tmdbId == null) {
                state.detailsLoading = false
                return
            }
            tmdbId
        }
    }
    state.detailsLoading = true
    runCatchingCancellable { services.tmdbService.details(resolved.type, resolved.id) }
        .onSuccess { state.details = it }
        .onFailure { error ->
            if (error is TmdbUnreachableException) {
                logger.warn(error) {
                    "tmdb: cannot load details for ${resolved.type.apiValue}/${resolved.id.value}"
                }
                state.detailsError = MessageKey.TMDB_UNREACHABLE
            } else {
                logger.error(error) {
                    "tmdb: details request failed for ${resolved.type.apiValue}/${resolved.id.value}"
                }
                state.detailsError = MessageKey.TMDB_DETAILS_FAILED
            }
        }
    state.detailsLoading = false
}

private suspend fun loadStoredTitle(state: TitlePageState, target: TitleTarget, services: TitleCardServices) {
    val details = state.details
    val stored = runCatchingCancellable { services.titleService.ensureTitle(target, details) }.getOrNull()
    state.storedTitleId = stored?.id
    // The resume note's own media type is a guess from the file name; the stored
    // title knows better once the release is linked to a series.
    val card = TitleCardBuilder.build(target, details)
    state.card = card
    if (stored != null && details != null && services.titleService.isReleaseBorn(stored)) {
        services.titleService.attachMetadata(stored, details)
    }
    if (stored != null) {
        // Torrents of the title: the block under the hero names the copy the
        // library already holds, so the user does not add a second one by accident.
        state.torrents = services.titleService.torrentsOf(stored.id)
        // Episode names come from the catalog and are stored before the block is
        // assembled, so a second open shows them without a network round trip.
        services.episodeCatalog.fillNames(stored.id, details)
        val files = filesOf(stored.id, services.titleService, services.torrServer)
        applyEpisodes(state, services.episodeCatalog.block(stored.id, details, files, card.resumeFile))
    }
}

private suspend fun searchReleases(
    state: TitlePageState,
    releaseQuery: ReleaseQuery,
    monitorSize: MonitorSize?,
    cardServices: TitleCardServices,
    playServices: TitlePlayServices,
) {
    val searchTargetSeason = state.episodes.upNext?.ref?.season
    state.releasesLoading = true
    state.releasesError = null
    runCatchingCancellable {
        val profile = playServices.recommender.profile(
            monitorSize = monitorSize,
            targetSeason = searchTargetSeason,
            titleId = state.storedTitleId,
        )
        val response = cardServices.searchService.search(
            query = releaseQuery.text,
            filters = SearchFilters(state.category, state.voice, state.quality, state.season),
            sort = state.sort,
            descending = state.descending,
            generation = state.refreshGeneration,
        )
        val ranking = playServices.recommender.rank(response.items, state.sort, state.descending, profile)
        state.response = response.copy(items = ranking.ordered)
        state.responseSeason = searchTargetSeason
        state.evaluations = ranking.evaluations
        state.bestKey = ranking.bestKey
        state.searched = true
    }.onFailure { error ->
        state.releasesError = when (error) {
            is JackettNotConfiguredException -> MessageKey.SEARCH_CONFIGURE_JACKETT

            is JackettAllUnavailableException -> MessageKey.SEARCH_JACKETT_UNAVAILABLE

            else -> {
                logger.error(error) { "jackett: release search failed unexpectedly" }
                MessageKey.SEARCH_FAILED
            }
        }
    }
    state.releasesLoading = false
}

/**
 * Files TorrServer holds for the title's torrents, keyed by hash.
 *
 * Only the video files are kept: the mapping is about what can be played, and a series
 * pack is mostly subtitles and samples. A torrent that is not in the server yet simply
 * has no entry, which reads as "not downloaded".
 */
private suspend fun filesOf(
    titleId: Long,
    service: TitleService,
    client: TorrServerClient,
): Map<String, List<TorrentFile>> {
    val hashes = service.hashesOf(titleId)
    if (hashes.isEmpty()) return emptyMap()
    val result = mutableMapOf<String, List<TorrentFile>>()
    hashes.forEach { hash ->
        val status = runCatchingCancellable { client.status(hash) }
            .onFailure { error ->
                if (error is TorrServerUnavailableException) {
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
