package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.TitleStatusService
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleRelease
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.releaseQuery
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.window.MonitorSize
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State and actions of the title card; a single Koin bean so it survives navigation. */
class TitleStateHolder(
    private val screen: TitleScreenScenarioService,
    statuses: TitleStatusService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(TitleUiState())

    /** Current title card state. */
    val state: StateFlow<TitleUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var updatesJob: Job? = null
    private var refreshJob: Job? = null
    private var loadGeneration = 0
    private var searchGeneration = 0
    private var monitorSize: MonitorSize? = null
    private var catalog: TitleCatalog? = null
    private var catalogKey: String? = null
    private var latestCatalogUpdate: String? = null
    private var audioChoice: CompletableDeferred<AudioOption?>? = null
    private var audioReleaseKey: String? = null

    private val reloadBlocks: suspend (Boolean) -> Unit = { includeResumeFile ->
        val snapshot = _state.value
        val titleId = snapshot.storedTitleId
        val titleCatalog = catalog
        if (titleId != null && titleCatalog != null) {
            val generation = loadGeneration
            val result = runCatchingCancellable {
                screen.reload(titleId, titleCatalog, snapshot.card?.resumeFile, includeResumeFile)
            }.onFailure { logger.error(it) { "title: cannot reload the title blocks" } }
                .getOrNull()
            if (generation == loadGeneration && result != null) {
                _state.update { current ->
                    current.copy(torrents = result.torrents).withEpisodes(result.episodes, current.card)
                }
            }
        }
    }

    private val startSearch: () -> Unit = {
        val snapshot = _state.value
        val query = snapshot.releaseQuery
        if (query != null && snapshot.target != null) {
            searchJob?.cancel()
            val generation = ++searchGeneration
            val loadGenerationAtStart = loadGeneration
            val searchQuery = TitleSearchQuery(
                query = query.text,
                storedTitleId = snapshot.storedTitleId,
                targetSeason = snapshot.episodes.upNext?.ref?.season,
                category = snapshot.category,
                voice = snapshot.voice,
                quality = snapshot.quality,
                season = snapshot.season,
                sort = snapshot.sort,
                descending = snapshot.descending,
                generation = snapshot.refreshGeneration,
                monitorSize = monitorSize,
            )
            searchJob = scope.launch {
                _state.update { it.copy(releasesLoading = true, releasesError = null) }
                val outcome = runCatchingCancellable { screen.search(searchQuery) }
                    .onFailure { logger.error(it) { "title: cannot search releases" } }
                    .getOrNull()
                if (generation != searchGeneration || loadGenerationAtStart != loadGeneration) return@launch
                when (outcome) {
                    is TitleSearchOutcome.Success -> _state.update { current ->
                        current.copy(
                            response = outcome.response,
                            responseSeason = outcome.responseSeason,
                            evaluations = outcome.evaluations,
                            bestKey = outcome.bestKey,
                            searched = true,
                            releasesLoading = false,
                            releasesError = null,
                        )
                    }

                    is TitleSearchOutcome.Failure -> _state.update { current ->
                        current.copy(
                            releasesLoading = false,
                            releasesError = outcome.error.toMessageKey(),
                        )
                    }

                    null -> _state.update { it.copy(releasesLoading = false) }
                }
            }
        }
    }

    private val applyLoaded: (TitleLoadResult) -> Unit = { result ->
        catalog = result.catalog
        catalogKey = result.catalogKey
        _state.update { current ->
            current.copy(
                storedTitleId = result.storedTitleId,
                card = result.card,
                torrents = result.torrents,
                detailsError = result.detailsError?.toMessageKey(),
                detailsLoading = false,
                releaseQuery = result.card?.releaseQuery() ?: current.releaseQuery,
                resumeFileIndex = result.resumeFileIndex,
                status = result.status,
                favorite = result.favorite,
            ).withEpisodes(result.episodes, result.card)
        }
    }

    private val startCatalogUpdates: (TitleOpenTarget) -> Unit = { target ->
        updatesJob?.cancel()
        latestCatalogUpdate = null
        updatesJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            screen.catalogUpdates.collect { update ->
                latestCatalogUpdate = update.key
                val key = catalogKey ?: return@collect
                if (update.key == key) refreshFromCatalog(target, key)
            }
        }
    }

    private val refreshFromCatalog: (TitleOpenTarget, String) -> Unit = { target, key ->
        val generation = loadGeneration
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val result = runCatchingCancellable { screen.load(target) }
                .onFailure { logger.error(it) { "title: cannot reload the refreshed title" } }
                .getOrNull() ?: return@launch
            if (generation != loadGeneration || catalogKey != key) return@launch
            applyLoaded(result)
        }
    }

    private val loadTitle: (TitleOpenTarget) -> Unit = { target ->
        loadJob?.cancel()
        val generation = loadGeneration
        loadJob = scope.launch {
            _state.update { it.copy(detailsLoading = true, detailsError = null) }
            val result = runCatchingCancellable { screen.load(target) }
                .onFailure { logger.error(it) { "title: cannot load the title card" } }
                .getOrNull()
            if (generation != loadGeneration) return@launch
            if (result == null) {
                _state.update { it.copy(detailsLoading = false) }
                return@launch
            }
            applyLoaded(result)
            val key = result.catalogKey
            if (key != null && key == latestCatalogUpdate) {
                refreshFromCatalog(target, key)
            }
            startSearch()
        }
    }

    init {
        scope.launch {
            screen.adding.collect { adding ->
                _state.update { it.copy(adding = adding) }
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
        if (next == _state.value.target) return
        loadJob?.cancel()
        searchJob?.cancel()
        updatesJob?.cancel()
        refreshJob?.cancel()
        loadJob = null
        searchJob = null
        updatesJob = null
        refreshJob = null
        audioChoice?.complete(null)
        audioChoice = null
        audioReleaseKey = null
        loadGeneration++
        searchGeneration++
        catalog = null
        catalogKey = null
        latestCatalogUpdate = null
        val base = _state.value.resetPreservingFilters()
        if (next == null) {
            _state.value = base.copy(target = null)
            return
        }
        _state.value = base.copy(target = next, releaseQuery = next.releaseQuery())
        startCatalogUpdates(next)
        loadTitle(next)
    }

    /** Updates the monitor size the ranking profile depends on. */
    fun onMonitorSizeChanged(size: MonitorSize?) {
        if (monitorSize == size) return
        monitorSize = size
        if (_state.value.target != null) startSearch()
    }

    /** Selects a season in the episode block. */
    fun onSeasonSelected(season: Int) {
        _state.update { it.copy(selectedSeason = season, seasonListPinned = true) }
    }

    /** Applies a release filter change and searches again. */
    fun onFilterChange(filters: ReleaseFilters) {
        val previousSeason = _state.value.season
        _state.update { state ->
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
        _state.update { it.copy(refreshGeneration = it.refreshGeneration + 1) }
        startSearch()
    }

    /** Watches one release: adds it to the library, starts playback and reloads the card. */
    fun onWatch(release: TitleRelease) {
        val snapshot = _state.value
        val generation = loadGeneration
        audioReleaseKey = release.key
        scope.launch {
            val pickAudio: suspend (List<AudioOption>) -> AudioOption? = { options ->
                audioChoice?.complete(null)
                val answer = CompletableDeferred<AudioOption?>()
                audioChoice = answer
                _state.update { it.copy(pendingAudio = options) }
                try {
                    answer.await()
                } finally {
                    if (audioChoice === answer) audioChoice = null
                    _state.update { it.copy(pendingAudio = null) }
                }
            }
            val outcome = runCatchingCancellable {
                screen.watch(
                    releaseKey = release.key,
                    titleId = snapshot.storedTitleId,
                    continued = snapshot.episodes.upNext?.ref ?: snapshot.episodes.continueWatching?.ref,
                    pickAudio = pickAudio,
                )
            }.onFailure { logger.error(it) { "title: cannot watch the release" } }
                .getOrNull()
            if (generation != loadGeneration) return@launch
            val notice = when (outcome) {
                is TitleWatchOutcome.Watching -> MessageKey.WATCHING
                is TitleWatchOutcome.Failed -> MessageKey.of(outcome.messageKey) ?: MessageKey.TORRENT_ADD_FAILED
                null -> MessageKey.TORRENT_ADD_FAILED
            }
            _state.update { it.copy(notice = notice) }
            reloadBlocks(false)
        }
    }

    /** Plays one episode row of the series block. */
    fun onPlayEpisode(episode: TitleEpisodeRow) {
        val titleId = _state.value.storedTitleId
        scope.launch {
            runCatchingCancellable { screen.playEpisode(titleId, episode) }
                .onFailure { logger.error(it) { "title: cannot play the episode" } }
        }
    }

    /** Continues the file the card was opened from. */
    fun onResumeFile() {
        val snapshot = _state.value
        screen.playResume(snapshot.storedTitleId, snapshot.card?.resumeFile, snapshot.resumeFileIndex)
    }

    /** Dismisses the notice row. */
    fun onNoticeDismiss() {
        _state.update { it.copy(notice = null) }
    }

    /** Handles a collection status chosen on the open title. */
    val onStatusSelected: (TitleStatus) -> Unit = { status ->
        val titleId = _state.value.storedTitleId
        if (titleId != null) {
            val generation = loadGeneration
            scope.launch {
                val saved = runCatchingCancellable { statuses.setStatus(titleId, status) }
                    .onFailure { logger.error(it) { "title: cannot save collection status" } }
                    .getOrDefault(false)
                if (generation != loadGeneration) return@launch
                _state.update { current ->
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
        val snapshot = _state.value
        val titleId = snapshot.storedTitleId
        if (titleId != null) {
            val next = !snapshot.favorite
            val generation = loadGeneration
            scope.launch {
                val saved = runCatchingCancellable { statuses.setFavorite(titleId, next) }
                    .onFailure { logger.error(it) { "title: cannot save favorite mark" } }
                    .getOrDefault(false)
                if (generation != loadGeneration) return@launch
                _state.update { current ->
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
    fun onAudioPicked(option: AudioOption?) {
        audioChoice?.complete(option)
        audioChoice = null
        _state.update { it.copy(pendingAudio = null) }
    }

    /** Updates the rating of an audio option and refreshes the dialog and ranking. */
    fun onAudioRatingChanged(option: AudioOption, rating: Int) {
        val releaseKey = audioReleaseKey ?: return
        scope.launch {
            val updated = runCatchingCancellable { screen.rateAudio(releaseKey, option, rating) }
                .onFailure { logger.error(it) { "title: cannot rate the audio option" } }
                .getOrNull()
                ?: return@launch
            _state.update { state ->
                state.copy(
                    pendingAudio = if (state.pendingAudio != null) updated else null,
                    rankingRevision = state.rankingRevision + 1,
                )
            }
            startSearch()
        }
    }
}
