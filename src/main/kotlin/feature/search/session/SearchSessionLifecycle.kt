package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.domain.SearchFilterSelection
import com.github.korurg.feature.search.domain.SearchFilters
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.feature.search.domain.SearchRequest
import com.github.korurg.feature.search.domain.SearchResponse
import com.github.korurg.feature.search.domain.SearchSearchOutcome
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.shared.window.MonitorSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val QUERY_DEBOUNCE_MILLIS = 600L

internal fun SearchStateHolder.startSearchSession(monitorSize: MonitorSize?) {
    if (screenJob?.isActive == true) return
    currentMonitorSize = monitorSize
    val availability = service.tmdbAvailable
    mutableState.update { it.copy(tmdbAvailable = availability) }
    val job = SupervisorJob(scope.coroutineContext[Job])
    val screen = CoroutineScope(scope.coroutineContext + job)
    screenJob = job
    screenScope = screen
    screen.launch {
        service.inProgress.collect { adding -> mutableState.update { it.copy(adding = adding) } }
    }
    if (availability) {
        screen.launch {
            val names = service.genreNames()
            mutableState.update { it.copy(genreNames = names) }
        }
        service.refreshGenresInBackground()
    }
    val current = mutableState.value
    val searchQuery = current.query.trim()
    if (searchQuery == current.appliedQuery && current.searched) {
        debouncedQuery = current.appliedQuery
        triggerSearch(screen, debouncedQuery)
    } else {
        launchDebounce(screen)
    }
    restartSuggestions(screen)
}

internal fun SearchStateHolder.stopSearchSession() {
    searchGeneration.incrementAndGet()
    suggestionGeneration.incrementAndGet()
    queryJob?.cancel()
    queryJob = null
    searchJob?.cancel()
    searchJob = null
    suggestionJob?.cancel()
    suggestionJob = null
    screenScope?.cancel()
    screenScope = null
    screenJob?.cancel()
    screenJob = null
    mutableState.update { it.copy(loading = false, tmdbSearching = false) }
}

internal fun SearchStateHolder.changeSearchQuery(query: String) {
    if (mutableState.value.query == query) return
    mutableState.update { it.copy(query = query) }
    val activeScope = activeScope()
    launchDebounce(activeScope)
    restartSuggestions(activeScope)
}

internal fun SearchStateHolder.changeSearchFilters(selection: SearchFilterSelection) {
    mutableState.update {
        it.copy(
            category = selection.category,
            voice = selection.voice,
            quality = selection.quality,
            season = selection.season,
            sort = selection.sort,
            descending = selection.descending,
        )
    }
    triggerSearch(activeScope(), debouncedQuery)
}

internal fun SearchStateHolder.refreshSearchSession() {
    mutableState.update { it.copy(refreshGeneration = it.refreshGeneration + 1) }
    triggerSearch(activeScope(), debouncedQuery)
}

internal fun SearchStateHolder.resetSearchFilters() {
    mutableState.update { it.resetFilters() }
    triggerSearch(activeScope(), debouncedQuery)
}

internal fun SearchStateHolder.onRankingChanged() {
    triggerSearch(activeScope(), debouncedQuery)
}

internal fun SearchStateHolder.activeScope(): CoroutineScope = screenScope ?: scope

private fun SearchStateHolder.launchDebounce(screen: CoroutineScope) {
    queryJob?.cancel()
    queryJob = screen.launch {
        val current = mutableState.value
        val searchQuery = current.query.trim()
        if (searchQuery == current.appliedQuery && current.searched) {
            debouncedQuery = current.appliedQuery
            if (debouncedQuery.isNotEmpty()) runSearch(debouncedQuery, currentMonitorSize)
            return@launch
        }
        searchJob?.cancel()
        searchJob = null
        mutableState.update {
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

private fun SearchStateHolder.triggerSearch(
    screen: CoroutineScope,
    query: String,
    monitorSize: MonitorSize? = currentMonitorSize,
) {
    searchJob?.cancel()
    if (query.isEmpty()) {
        searchJob = null
        return
    }
    searchJob = screen.launch { runSearch(query, monitorSize) }
}

internal suspend fun SearchStateHolder.runSearch(query: String, monitorSize: MonitorSize? = null) {
    if (query.isEmpty()) return
    debouncedQuery = query
    if (service.tmdbAvailable) return
    val runKey = mutableState.value.runKey(query)
    val profile = service.rankingProfile(monitorSize)
    val current = mutableState.value
    if (runKey == current.lastRunKey && current.searched && profile == current.lastProfile) return
    val token = searchGeneration.incrementAndGet()
    mutableState.update {
        it.copy(
            lastRunKey = runKey,
            lastProfile = profile,
            appliedQuery = query,
            loading = true,
            error = null,
        )
    }
    val snapshot = mutableState.value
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
            is SearchSearchOutcome.Success -> mutableState.update {
                it.copy(
                    response = outcome.response,
                    evaluations = outcome.evaluations,
                    bestKey = outcome.bestKey,
                    searched = true,
                )
            }

            is SearchSearchOutcome.Failed -> mutableState.update {
                it.copy(error = searchErrorMessage(outcome.error))
            }
        }
    } finally {
        if (token == searchGeneration.get()) {
            mutableState.update { it.copy(loading = false) }
        }
    }
}
