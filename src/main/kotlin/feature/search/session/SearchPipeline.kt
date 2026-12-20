package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.domain.SearchFilterSelection
import com.github.korurg.feature.search.domain.SearchFilters
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.feature.search.domain.SearchRequest
import com.github.korurg.feature.search.domain.SearchResponse
import com.github.korurg.feature.search.domain.SearchSearchOutcome
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.feature.search.ui.SearchUiState
import com.github.korurg.shared.window.MonitorSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private const val QUERY_DEBOUNCE_MILLIS = 600L

/** Search/debounce pipeline behind the search state holder. */
internal class SearchPipeline(
    private val state: MutableStateFlow<SearchUiState>,
    private val service: SearchScreenService,
    private val scope: CoroutineScope,
) {
    private var screenJob: Job? = null
    private var screenScope: CoroutineScope? = null
    private var queryJob: Job? = null
    private var searchJob: Job? = null
    private var debouncedQuery: String = ""
    private var currentMonitorSize: MonitorSize? = null
    private val searchGeneration = AtomicLong(0)

    private val activeScope: CoroutineScope get() = screenScope ?: scope

    /** Starts screen-scoped search work; repeated calls while active are ignored. */
    fun start(monitorSize: MonitorSize? = null) {
        if (screenJob?.isActive == true) return
        currentMonitorSize = monitorSize
        val availability = service.tmdbAvailable
        state.update { current ->
            val source = if (current.sourceChosen) {
                current.source
            } else if (availability) {
                SearchSource.TMDB
            } else {
                SearchSource.JACKETT
            }
            current.copy(tmdbAvailable = availability, source = source)
        }
        val job = SupervisorJob(scope.coroutineContext[Job])
        val screen = CoroutineScope(scope.coroutineContext + job)
        screenJob = job
        screenScope = screen
        screen.launch {
            service.inProgress.collect { adding -> state.update { it.copy(adding = adding) } }
        }
        if (availability) {
            screen.launch {
                val names = service.genreNames()
                state.update { it.copy(genreNames = names) }
            }
            service.refreshGenresInBackground()
        }
        val current = state.value
        val searchQuery = current.query.trim()
        if (searchQuery == current.appliedQuery && current.searched) {
            debouncedQuery = current.appliedQuery
            triggerSearch(screen, debouncedQuery)
        } else {
            launchDebounce(screen)
        }
    }

    /** Cancels screen-scoped search work; state survives navigation. */
    fun stop() {
        searchGeneration.incrementAndGet()
        queryJob?.cancel()
        queryJob = null
        searchJob?.cancel()
        searchJob = null
        screenScope?.cancel()
        screenScope = null
        screenJob?.cancel()
        screenJob = null
        state.update { it.copy(loading = false) }
    }

    /** Updates the query and restarts the debounced search. */
    fun onQueryChanged(query: String) {
        if (state.value.query == query) return
        state.update { it.copy(query = query) }
        launchDebounce(activeScope)
    }

    /** Applies a whole filter selection and reruns the search. */
    fun onFiltersChanged(selection: SearchFilterSelection) {
        state.update {
            it.copy(
                category = selection.category,
                voice = selection.voice,
                quality = selection.quality,
                season = selection.season,
                sort = selection.sort,
                descending = selection.descending,
            )
        }
        triggerSearch(activeScope, debouncedQuery)
    }

    /** Selects the search source explicitly. */
    fun onSourceSelected(source: SearchSource) {
        state.update { it.copy(sourceChosen = true, source = source) }
        triggerSearch(activeScope, debouncedQuery)
    }

    /** Increments the refresh generation and runs the search again. */
    fun onRefresh() {
        state.update { it.copy(refreshGeneration = it.refreshGeneration + 1) }
        triggerSearch(activeScope, debouncedQuery)
    }

    /** Clears every filter and reruns the current search. */
    fun onResetFilters() {
        state.update { it.resetFilters() }
        triggerSearch(activeScope, debouncedQuery)
    }

    /** Re-runs the current search after a studio rating changed. */
    fun onRankingChanged() {
        triggerSearch(activeScope, debouncedQuery)
    }

    /** Runs one Jackett search unless the same run key and profile are already loaded. */
    suspend fun runSearch(query: String, monitorSize: MonitorSize? = null) {
        if (query.isEmpty()) return
        debouncedQuery = query
        if (service.tmdbAvailable && state.value.source == SearchSource.TMDB) return
        val runKey = state.value.runKey(query)
        val profile = service.rankingProfile(monitorSize)
        val current = state.value
        if (runKey == current.lastRunKey && current.searched && profile == current.lastProfile) return
        val token = searchGeneration.incrementAndGet()
        state.update {
            it.copy(
                lastRunKey = runKey,
                lastProfile = profile,
                appliedQuery = query,
                loading = true,
                error = null,
            )
        }
        val snapshot = state.value
        try {
            val outcome = service.search(
                SearchRequest(
                    query = query,
                    filters = SearchFilters(
                        category = snapshot.category,
                        voice = snapshot.voice,
                        quality = snapshot.quality,
                        season = snapshot.season,
                    ),
                    sort = snapshot.sort,
                    descending = snapshot.descending,
                    generation = snapshot.refreshGeneration,
                    profile = profile,
                ),
            )
            if (token != searchGeneration.get()) return
            when (outcome) {
                is SearchSearchOutcome.Success -> state.update {
                    it.copy(
                        response = outcome.response,
                        evaluations = outcome.evaluations,
                        bestKey = outcome.bestKey,
                        searched = true,
                    )
                }

                is SearchSearchOutcome.Failed -> state.update {
                    it.copy(error = searchErrorMessage(outcome.error))
                }
            }
        } finally {
            if (token == searchGeneration.get()) {
                state.update { it.copy(loading = false) }
            }
        }
    }

    private fun launchDebounce(screen: CoroutineScope) {
        queryJob?.cancel()
        queryJob = screen.launch {
            val current = state.value
            val searchQuery = current.query.trim()
            if (searchQuery == current.appliedQuery && current.searched) {
                debouncedQuery = current.appliedQuery
                if (debouncedQuery.isNotEmpty()) runSearch(debouncedQuery, currentMonitorSize)
                return@launch
            }
            searchJob?.cancel()
            searchJob = null
            state.update {
                it.copy(
                    response = SearchResponse(),
                    evaluations = emptyMap(),
                    bestKey = null,
                    lastProfile = null,
                    searched = false,
                    error = null,
                    loading = false,
                ).resetFilters()
            }
            if (searchQuery.length < SearchQueryRules.MIN_QUERY_LENGTH) {
                debouncedQuery = ""
                return@launch
            }
            delay(QUERY_DEBOUNCE_MILLIS)
            debouncedQuery = searchQuery
            runSearch(searchQuery, currentMonitorSize)
        }
    }

    private fun triggerSearch(screen: CoroutineScope, query: String, monitorSize: MonitorSize? = currentMonitorSize) {
        searchJob?.cancel()
        if (query.isEmpty()) {
            searchJob = null
            return
        }
        searchJob = screen.launch { runSearch(query, monitorSize) }
    }
}
