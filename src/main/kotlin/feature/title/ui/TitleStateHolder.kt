package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.releaseQuery
import com.github.korurg.feature.title.screen.TitleReleaseScenarioService
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.title.session.finishWatch
import com.github.korurg.feature.title.session.loadTitle
import com.github.korurg.feature.title.session.playEpisodeFile
import com.github.korurg.feature.title.session.playEpisodeRelease
import com.github.korurg.feature.title.session.reloadBlocks
import com.github.korurg.feature.title.session.startCatalogUpdates
import com.github.korurg.feature.title.session.startSearch
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioChoiceSession
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.window.MonitorSize
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State and actions of the title card; a single Koin bean so it survives navigation. */
class TitleStateHolder(
    internal val screen: TitleScreenScenarioService,
    internal val releaseScenario: TitleReleaseScenarioService,
    internal val scope: CoroutineScope,
) {
    internal val mutableState = MutableStateFlow(TitleUiState())

    /** Current title card state. */
    val state: StateFlow<TitleUiState> = mutableState.asStateFlow()

    internal var loadJob: Job? = null
    internal var searchJob: Job? = null
    internal var updatesJob: Job? = null
    internal var refreshJob: Job? = null
    internal var loadGeneration = 0
    internal var searchGeneration = 0
    internal var monitorSize: MonitorSize? = null
    internal var catalog: TitleCatalog? = null
    internal var catalogKey: String? = null
    internal var latestCatalogUpdate: String? = null
    internal var audioReleaseKey: String? = null
    internal val audioChoice = AudioChoiceSession { request ->
        mutableState.update { it.copy(pendingAudio = request) }
    }

    init {
        scope.launch {
            screen.adding.collect { adding ->
                mutableState.update { it.copy(adding = adding) }
            }
        }
        scope.launch {
            var wasPlaying = screen.activePlayback.value != null
            screen.activePlayback.collect { active ->
                val playing = active != null
                if (wasPlaying && !playing) {
                    scope.launch { reloadBlocks(true) }
                }
                wasPlaying = playing
            }
        }
    }

    /** Opens the requested title; `null` closes the card. */
    fun onOpen(next: TitleOpenTarget?) {
        if (next == mutableState.value.target) return
        loadJob?.cancel()
        searchJob?.cancel()
        updatesJob?.cancel()
        refreshJob?.cancel()
        loadJob = null
        searchJob = null
        updatesJob = null
        refreshJob = null
        audioChoice.cancel()
        audioReleaseKey = null
        loadGeneration++
        searchGeneration++
        catalog = null
        catalogKey = null
        latestCatalogUpdate = null
        val base = mutableState.value.resetPreservingFilters()
        if (next == null) {
            mutableState.value = base.copy(target = null)
            return
        }
        mutableState.value = base.copy(
            target = next,
            releaseQuery = next.releaseQuery(),
            detailsLoading = true,
        )
        startCatalogUpdates(next)
        loadTitle(next)
    }

    /** Updates the monitor size the ranking profile depends on. */
    fun onMonitorSizeChanged(size: MonitorSize?) {
        if (monitorSize == size) return
        monitorSize = size
        if (mutableState.value.target != null) startSearch()
    }

    /** Selects a season in the episode block. */
    fun onSeasonSelected(season: Int) {
        val current = mutableState.value
        val shouldSearch = !current.seasonFilterPinned && current.season != season
        mutableState.update { state ->
            state.copy(
                selectedSeason = season,
                seasonListPinned = true,
                season = if (state.seasonFilterPinned) state.season else season,
            )
        }
        if (shouldSearch) startSearch()
    }

    /** Applies a release filter change and searches again. */
    fun onFilterChange(filters: ReleaseFilters) {
        val previousSeason = mutableState.value.season
        mutableState.update { state ->
            state.copy(
                category = filters.category,
                voice = filters.voice,
                quality = filters.quality,
                season = filters.season,
                seasonFilterPinned = state.seasonFilterPinned || filters.season != previousSeason,
                sort = filters.sort,
                descending = filters.descending,
            )
        }
        startSearch()
    }

    /** Bypasses the search cache and searches again. */
    fun onRefresh() {
        mutableState.update { it.copy(refreshGeneration = it.refreshGeneration + 1) }
        startSearch()
    }

    /** Watches one release: adds it to the library, starts playback and reloads the card. */
    fun onWatch(release: SearchResult) {
        val snapshot = mutableState.value
        val generation = loadGeneration
        audioReleaseKey = release.key
        scope.launch {
            val continued = snapshot.episodes.upNext?.ref ?: snapshot.episodes.continueWatching?.ref
            val seasonNumber = snapshot.selectedSeason ?: continued?.season
            val pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult? = { request ->
                audioChoice.await(request)
            }
            val outcome = runCatchingCancellable {
                releaseScenario.watch(
                    releaseKey = release.key,
                    titleId = snapshot.storedTitleId,
                    continued = continued,
                    pickAudio = pickAudio,
                    seasonNumber = seasonNumber,
                )
            }.onFailure { logger.error(it) { "title: cannot watch the release" } }
                .getOrNull()
            finishWatch(outcome, generation)
        }
    }

    /** Plays one episode row of the series block. */
    fun onPlayEpisode(episode: TitleEpisodeRow) {
        when (val action = mutableState.value.episodePlayAction(episode)) {
            EpisodePlayAction.File -> playEpisodeFile(episode)
            is EpisodePlayAction.Release -> playEpisodeRelease(episode, action.release)
            is EpisodePlayAction.Unavailable -> Unit
        }
    }

    /** Continues the file the card was opened from. */
    fun onResumeFile() {
        val snapshot = mutableState.value
        screen.playResume(snapshot.storedTitleId, snapshot.card?.resumeFile, snapshot.resumeFileIndex)
    }

    /** Dismisses the notice row. */
    fun onNoticeDismiss() {
        mutableState.update { it.copy(notice = null) }
    }

    /** Handles a collection status chosen on the open title. */
    val onStatusSelected: (TitleStatus) -> Unit = { status ->
        val titleId = mutableState.value.storedTitleId
        if (titleId != null) {
            val generation = loadGeneration
            scope.launch {
                val saved = runCatchingCancellable { screen.setStatus(titleId, status) }
                    .onFailure { logger.error(it) { "title: cannot save collection status" } }
                    .getOrDefault(false)
                if (generation != loadGeneration) return@launch
                mutableState.update { current ->
                    if (saved) {
                        current.copy(status = status)
                    } else {
                        current.copy(notice = MessageKey.COLLECTION_STATUS_SAVE_FAILED)
                    }
                }
            }
        }
    }

    /** Toggles the favourite mark of the open title. */
    val onFavoriteToggle: () -> Unit = {
        val snapshot = mutableState.value
        val titleId = snapshot.storedTitleId
        if (titleId != null) {
            val next = !snapshot.favorite
            val generation = loadGeneration
            scope.launch {
                val saved = runCatchingCancellable { screen.setFavorite(titleId, next) }
                    .onFailure { logger.error(it) { "title: cannot save favorite mark" } }
                    .getOrDefault(false)
                if (generation != loadGeneration) return@launch
                mutableState.update { current ->
                    if (saved) {
                        current.copy(favorite = next)
                    } else {
                        current.copy(notice = MessageKey.COLLECTION_FAVORITE_SAVE_FAILED)
                    }
                }
            }
        }
    }

    /** Picks an audio option, or dismisses the dialog with `null`. */
    fun onAudioPicked(option: AudioOption?, rememberForSeason: Boolean = false) {
        audioChoice.answer(option?.let { AudioChoiceResult(it, rememberForSeason) })
    }

    /** Updates the rating of an audio option and refreshes the dialog and ranking. */
    fun onAudioRatingChanged(option: AudioOption, rating: Int) {
        val releaseKey = audioReleaseKey ?: return
        scope.launch {
            val updated = runCatchingCancellable { releaseScenario.rateAudio(releaseKey, option, rating) }
                .onFailure { logger.error(it) { "title: cannot rate the audio option" } }
                .getOrNull()
                ?: return@launch
            mutableState.update { state ->
                state.copy(
                    pendingAudio = if (state.pendingAudio != null) {
                        state.pendingAudio.copy(options = updated)
                    } else {
                        null
                    },
                    rankingRevision = state.rankingRevision + 1,
                )
            }
            startSearch()
        }
    }
}
