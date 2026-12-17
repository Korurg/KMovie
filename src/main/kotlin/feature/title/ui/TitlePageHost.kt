package com.github.korurg.feature.title.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.ui.AudioPickerDialogHost
import com.github.korurg.feature.audio.ui.rememberAudioPicker
import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.episodes.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.episodes.domain.facts
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.tmdb.ReleaseQuery
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.LanguageState
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.ui.MessageKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Loads a title card and renders it.
 *
 * The loading itself is the place where "TMDB is optional" is implemented: details are
 * fetched when the integration is available and the card does not depend on them. The
 * same flow runs for a TMDB suggestion and for a Jackett result, only the entry point
 * differs — which is why there is one screen instead of two.
 */
@Composable
fun TitlePageHost(
    state: TitlePageState,
    onBack: () -> Unit,
    titleService: TitleService = koinInject(),
    episodeCatalog: EpisodeCatalog = koinInject(),
    tmdbService: TmdbService = koinInject(),
    searchService: SearchService = koinInject(),
    watchRelease: WatchRelease = koinInject(),
    addService: LibraryAddService = koinInject(),
    playService: PlaybackService = koinInject(),
    torrServer: TorrServerClient = koinInject(),
    languageState: LanguageState = koinInject(),
    audioService: AudioService = koinInject(),
    monitorSize: MonitorSize? = null,
    recommender: ReleaseRecommender = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val audioPicker = rememberAudioPicker()
    var currentAudioResult: SearchResult? by remember { mutableStateOf(null) }
    val target = state.target ?: return

    fun applyEpisodes(next: TitleEpisodes) {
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

    // Details are a bonus: a failure leaves the card assembled from the target alone.
    //
    // A card opened from a resume note carries no TMDB id, but its torrent is linked
    // to a title row that already has one — that id is what makes the poster and the
    // episode catalog appear, exactly as the poster did on the home rail.
    LaunchedEffect(target) {
        state.detailsLoading = false
        state.detailsError = null
        state.details = null
        if (!tmdbService.available) return@LaunchedEffect

        val resolved = when (target) {
            is TitleTarget.Tmdb -> target

            is TitleTarget.Release, is TitleTarget.Resume -> {
                val tmdbId = runCatchingCancellable { titleService.tmdbTargetOf(target) }.getOrNull()
                if (tmdbId == null) {
                    state.detailsLoading = false
                    return@LaunchedEffect
                }
                tmdbId
            }
        }
        state.detailsLoading = true
        try {
            state.details = tmdbService.details(resolved.type, resolved.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: TmdbUnreachableException) {
            state.detailsError = MessageKey.TMDB_UNREACHABLE
        } catch (_: Exception) {
            state.detailsError = MessageKey.TMDB_DETAILS_FAILED
        } finally {
            state.detailsLoading = false
        }
    }

    // The stored title: created on open, so the series block and the releases have an
    // owner even before the first Watch, and the release-born path has a row to grow on.
    LaunchedEffect(target, state.details) {
        val details = state.details
        val stored = runCatchingCancellable { titleService.ensureTitle(target, details) }.getOrNull()
        state.storedTitleId = stored?.id
        // The resume note's own media type is a guess from the file name; the stored
        // title knows better once the release is linked to a series.
        val card = TitleCardBuilder.build(target, details)
        state.card = card
        if (stored != null && details != null && titleService.isReleaseBorn(stored)) {
            titleService.attachMetadata(stored, details)
        }
        if (stored != null) {
            // Torrents of the title: the block under the hero names the copy the
            // library already holds, so the user does not add a second one by accident.
            state.torrents = titleService.torrentsOf(stored.id)
            // Episode names come from the catalog and are stored before the block is
            // assembled, so a second open shows them without a network round trip.
            episodeCatalog.fillNames(stored.id, details)
            val files = filesOf(stored.id, titleService, torrServer)
            applyEpisodes(episodeCatalog.block(stored.id, details, files, card.resumeFile))
        }
    }

    val releaseQuery = remember(state.details, target) {
        val details = state.details
        if (details != null) {
            ReleaseQuery(details.title, details.releaseYear)
        } else {
            when (target) {
                is TitleTarget.Tmdb -> ReleaseQuery(target.title, target.releaseYear)
                is TitleTarget.Release -> ReleaseQuery(target.name, target.year)
                is TitleTarget.Resume -> ReleaseQuery(target.name, target.year)
            }
        }
    }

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
        state.releasesLoading = true
        state.releasesError = null
        try {
            val profile = recommender.profile(
                monitorSize = monitorSize,
                targetSeason = searchTargetSeason,
                titleId = state.storedTitleId,
            )
            val response = searchService.search(
                query = releaseQuery.text,
                filters = SearchFilters(state.category, state.voice, state.quality, state.season),
                sort = state.sort,
                descending = state.descending,
                generation = state.refreshGeneration,
            )
            val ranking = recommender.rank(response.items, state.sort, state.descending, profile)
            state.response = response.copy(items = ranking.ordered)
            state.responseSeason = searchTargetSeason
            state.evaluations = ranking.evaluations
            state.bestKey = ranking.bestKey
            state.searched = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: JackettNotConfiguredException) {
            state.releasesError = MessageKey.SEARCH_CONFIGURE_JACKETT
        } catch (_: JackettAllUnavailableException) {
            state.releasesError = MessageKey.SEARCH_JACKETT_UNAVAILABLE
        } catch (_: Exception) {
            state.releasesError = MessageKey.SEARCH_FAILED
        } finally {
            state.releasesLoading = false
        }
    }

    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            playService.consumeNotice()
        }
    }

    // The playhead is stored when VLC exits, so the series block and the next-episode
    // target are reloaded once the active session ends instead of staying on the old
    // season until the card is reopened.
    val activePlayback by playService.active.collectAsState()
    var wasPlaying by remember { mutableStateOf(activePlayback != null) }
    LaunchedEffect(activePlayback) {
        val playing = activePlayback != null
        if (wasPlaying && !playing) {
            val storedId = state.storedTitleId
            if (storedId != null) {
                val files = filesOf(storedId, titleService, torrServer)
                applyEpisodes(episodeCatalog.block(storedId, state.details, files, state.card?.resumeFile))
                state.torrents = titleService.torrentsOf(storedId)
            }
        }
        wasPlaying = playing
    }

    val card = state.card ?: return

    // The file id is a sorted position and moves with the list, so it is resolved
    // once the torrent is loaded and kept for the hero's resume button.
    LaunchedEffect(card.resumeFile) {
        val resume = card.resumeFile ?: return@LaunchedEffect
        state.resumeFileIndex = runCatchingCancellable {
            torrServer.status(resume.torrentHash)?.allFiles
                ?.firstOrNull { it.path == resume.filePath }?.id
        }.getOrNull() ?: 0
    }

    /** Plays one episode: the mapped file of the torrent it belongs to. */
    fun playEpisode(row: EpisodeRow) {
        val hash = row.torrentHash ?: return
        val path = row.filePath ?: return
        // The mapping is the authority on the file; the index is only a hint, but it
        // saves a status round trip when it is known.
        scope.launch {
            val file = if (row.fileIndex > 0) {
                TorrentFile(row.fileIndex, path)
            } else {
                runCatchingCancellable { torrServer.status(hash)?.files?.firstOrNull { it.path == path } }.getOrNull()
                    ?: TorrentFile(0, path)
            }
            playService.play(
                PlaybackRequest(
                    torrentHash = hash,
                    filePath = path,
                    fileIndex = file.id,
                    fallbackFile = file,
                    titleId = state.storedTitleId,
                    restartFromBeginning = row.progress?.watchedToEnd == true,
                ),
            )
        }
    }

    val adding by addService.inProgress.collectAsState()
    TitleDetailsPage(
        adding = adding,
        model = TitleDetailsModel(
            card = card,
            episodes = state.episodes,
            selectedSeason = state.selectedSeason,
            torrents = state.torrents,
            currentTorrentHash = card.resumeFile?.torrentHash,
            releaseQuery = releaseQuery,
            response = state.response,
            responseSeason = state.responseSeason,
            evaluations = state.evaluations,
            bestKey = state.bestKey,
            loading = state.releasesLoading,
            error = state.releasesError,
            notice = state.notice,
            facts = card.facts(),
            people = card.cast.map { PersonRow(it.name, it.role) } +
                card.directors.map { PersonRow(it, null) },
            filters = ReleaseFilters(
                category = state.category,
                voice = state.voice,
                quality = state.quality,
                season = state.season,
                sort = state.sort,
                descending = state.descending,
            ),
        ),
        actions = TitleDetailsActions(
            onSeasonSelected = {
                state.selectedSeason = it
                state.seasonListPinned = true
            },
            onPlayEpisode = ::playEpisode,
            onFilterChange = { filters ->
                state.category = filters.category
                state.voice = filters.voice
                state.quality = filters.quality
                if (filters.season != state.season) {
                    state.seasonFilterPinned = true
                }
                state.season = filters.season
                state.sort = filters.sort
                state.descending = filters.descending
            },
            onResumeFile = resumeFile@{
                val resume = card.resumeFile ?: return@resumeFile
                playService.play(
                    PlaybackRequest(
                        torrentHash = resume.torrentHash,
                        filePath = resume.filePath,
                        fileIndex = state.resumeFileIndex,
                        fallbackFile = TorrentFile(state.resumeFileIndex, resume.filePath),
                        titleId = state.storedTitleId,
                    ),
                )
            },
            onWatch = { result ->
                currentAudioResult = result
                scope.launch {
                    state.notice = watchRelease.watch(
                        result = result,
                        titleId = state.storedTitleId,
                        // A series continues at its next episode: the release may be a whole
                        // season pack, and its largest file is not where watching starts.
                        continued = state.episodes.upNext?.ref ?: state.episodes.continueWatching?.ref,
                        pickAudio = { options -> audioPicker.pick(options) },
                    )
                    // The release just watched is now part of the title: reload so the
                    // list, the torrent block and the episode block include it without
                    // reopening the card.
                    val files = state.storedTitleId?.let { filesOf(it, titleService, torrServer) }.orEmpty()
                    state.storedTitleId?.let {
                        applyEpisodes(episodeCatalog.block(it, state.details, files))
                        state.torrents = titleService.torrentsOf(it)
                    }
                }
            },
            onBack = {
                state.reset()
                onBack()
            },
            onRefresh = { state.refreshGeneration++ },
            onNoticeDismiss = { state.notice = null },
        ),
    )

    AudioPickerDialogHost(
        picker = audioPicker,
        onRatingChange = { option, rating ->
            val updated = withContext(Dispatchers.IO) {
                runCatching { audioService.rate(option, rating) }.getOrNull()
                val result = currentAudioResult ?: return@withContext emptyList()
                runCatching { audioService.optionsFor(result) }.getOrDefault(emptyList())
            }
            state.rankingRevision++
            updated
        },
    )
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
        val files = runCatchingCancellable { client.status(hash)?.files }.getOrNull().orEmpty()
        // The parser needs the whole list, including samples: skipping a small video
        // is what leaves an episode without a file.
        if (files.isNotEmpty()) result[hash] = files
    }
    return result
}
