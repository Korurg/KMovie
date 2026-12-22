package com.github.korurg.feature.collection.ui

import com.github.korurg.feature.collection.CollectionActionService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionSort
import com.github.korurg.feature.collection.ui.mapper.toMessageKey
import com.github.korurg.feature.collection.ui.mapper.toQuery
import com.github.korurg.feature.collection.ui.mapper.toUiState
import com.github.korurg.feature.collection.ui.mapper.viewModeOf
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private val logger = KotlinLogging.logger {}

/**
 * State and actions of the collection screen.
 *
 * Screen-scoped page loads run in a child scope and are cancelled on leave, while
 * the selected section, search, sort and view modes survive navigation. Playback
 * availability follows the action service, and item actions map outcomes to notices.
 */
internal class CollectionStateHolder(
    private val collectionService: CollectionService,
    private val actionService: CollectionActionService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CollectionUiState(playbackAvailable = actionService.playbackAvailable.value))

    /** Current screen state. */
    val state: StateFlow<CollectionUiState> = _state.asStateFlow()

    private val loadGeneration = AtomicLong(0)
    private val actionGeneration = AtomicLong(0)
    private var playJob: Job? = null
    private var screenJob: Job? = null
    private var screenScope: CoroutineScope? = null

    init {
        scope.launch {
            actionService.playbackAvailable.collect { available ->
                _state.update { it.copy(playbackAvailable = available) }
            }
        }
    }

    /** Starts loading the selected section; repeated calls while active are ignored. */
    fun onScreenEntered() {
        if (screenJob?.isActive == true) return
        val job = SupervisorJob(scope.coroutineContext[Job])
        screenJob = job
        screenScope = CoroutineScope(scope.coroutineContext + job)
        reload()
    }

    /** Cancels in-flight loads when the screen leaves; filters and view modes stay. */
    fun onScreenExited() {
        screenScope?.cancel()
        screenScope = null
        screenJob = null
        loadGeneration.incrementAndGet()
        _state.update { it.copy(loading = false, loadingMore = false) }
    }

    /** Switches the section, keeping search and sort. */
    fun onSectionSelected(section: CollectionSection) {
        _state.update { it.copy(section = section, pendingRemoval = null) }
        reload()
    }

    /** Updates the search text and reloads the section. */
    fun onQueryChanged(query: String) {
        _state.update { it.copy(query = query) }
        reload()
    }

    /** Updates the date order and reloads the section. */
    fun onSortChanged(sort: CollectionSort) {
        _state.update { it.copy(sort = sort) }
        reload()
    }

    /** Toggles list/grid for the current section only. */
    fun onViewModeToggle() {
        _state.update { current ->
            val section = current.section
            val next = if (current.viewModeOf(section) == CollectionViewMode.LIST) {
                CollectionViewMode.GRID
            } else {
                CollectionViewMode.LIST
            }
            current.copy(viewModes = current.viewModes + (section to next))
        }
    }

    /** Loads the next page when available. */
    fun onLoadMore() {
        val current = _state.value
        val screen = screenScope ?: return
        if (current.loading || current.loadingMore || !current.hasMore) return
        val generation = loadGeneration.get()
        _state.update { it.copy(loadingMore = true) }
        screen.launch {
            val page = runCatchingCancellable { collectionService.load(current.toQuery(offset = current.items.size)) }
                .onFailure { logger.error(it) { "collection: loading more failed unexpectedly" } }
                .getOrNull()
            if (generation != loadGeneration.get()) return@launch
            if (page == null) {
                _state.update { current ->
                    if (generation != loadGeneration.get()) {
                        current
                    } else {
                        current.copy(loadingMore = false, notice = MessageKey.COLLECTION_LOAD_FAILED)
                    }
                }
            } else {
                _state.update { current ->
                    if (generation != loadGeneration.get()) {
                        current
                    } else {
                        current.copy(
                            items = current.items + page.items.map { item -> item.toUiState() },
                            counts = page.counts,
                            total = page.total,
                            hasMore = page.hasMore,
                            loadingMore = false,
                        )
                    }
                }
            }
        }
    }

    /** Handles an item, notice or retry intent. */
    fun onIntent(intent: CollectionIntent) {
        when (intent) {
            is CollectionIntent.Continue -> play(intent.item.titleId, restartFromBeginning = false)

            is CollectionIntent.WatchFromStart -> play(intent.item.titleId, restartFromBeginning = true)

            is CollectionIntent.RemoveRequested -> _state.update { it.copy(pendingRemoval = intent.item) }

            CollectionIntent.RemoveDismissed -> _state.update { it.copy(pendingRemoval = null) }

            CollectionIntent.RemoveConfirmed -> {
                val item = _state.value.pendingRemoval ?: return
                _state.update { it.copy(pendingRemoval = null) }
                playJob?.cancel()
                val generation = actionGeneration.incrementAndGet()
                scope.launch {
                    val deleted = actionService.deleteHistory(item.titleId)
                    if (deleted.isSuccess) {
                        _state.update { current ->
                            if (generation != actionGeneration.get()) {
                                current
                            } else {
                                current.copy(notice = MessageKey.COLLECTION_HISTORY_DELETED)
                            }
                        }
                        reload()
                    } else {
                        _state.update { current ->
                            if (generation != actionGeneration.get()) {
                                current
                            } else {
                                current.copy(notice = MessageKey.COLLECTION_HISTORY_DELETE_FAILED)
                            }
                        }
                    }
                }
            }

            CollectionIntent.NoticeDismissed -> {
                actionGeneration.incrementAndGet()
                _state.update { it.copy(notice = null) }
            }

            CollectionIntent.Retry -> reload()
        }
    }

    private fun play(titleId: Long, restartFromBeginning: Boolean) {
        playJob?.cancel()
        val generation = actionGeneration.incrementAndGet()
        playJob = scope.launch {
            val outcome = actionService.play(titleId, restartFromBeginning)
            _state.update { current ->
                if (generation != actionGeneration.get()) {
                    current
                } else {
                    current.copy(notice = outcome.toMessageKey())
                }
            }
        }
    }

    private fun reload() {
        val screen = screenScope ?: return
        val generation = loadGeneration.incrementAndGet()
        val query = _state.value.toQuery(offset = 0)
        _state.update {
            it.copy(
                items = emptyList(),
                total = 0,
                hasMore = false,
                loading = true,
                loadingMore = false,
                error = null,
            )
        }
        screen.launch {
            val page = runCatchingCancellable { collectionService.load(query) }
                .onFailure { logger.error(it) { "collection: load failed unexpectedly" } }
                .getOrNull()
            if (generation != loadGeneration.get()) return@launch
            if (page == null) {
                _state.update { current ->
                    if (generation != loadGeneration.get()) {
                        current
                    } else {
                        current.copy(loading = false, error = MessageKey.COLLECTION_LOAD_FAILED)
                    }
                }
            } else {
                _state.update { current ->
                    if (generation != loadGeneration.get()) {
                        current
                    } else {
                        current.copy(
                            items = page.items.map { item -> item.toUiState() },
                            counts = page.counts,
                            total = page.total,
                            hasMore = page.hasMore,
                            loading = false,
                            error = null,
                        )
                    }
                }
            }
        }
    }
}
