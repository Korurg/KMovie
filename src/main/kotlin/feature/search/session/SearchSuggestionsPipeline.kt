package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.feature.search.domain.SearchSuggestionsOutcome
import com.github.korurg.feature.search.ui.SearchUiState
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private const val SUGGESTION_DEBOUNCE_MILLIS = 500L

/** Debounced TMDB suggestions pipeline behind the search state holder. */
internal class SearchSuggestionsPipeline(
    private val state: MutableStateFlow<SearchUiState>,
    private val service: SearchScreenService,
    private val scope: CoroutineScope,
) {
    private var screenJob: Job? = null
    private var screenScope: CoroutineScope? = null
    private var suggestionJob: Job? = null
    private val suggestionGeneration = AtomicLong(0)

    private val activeScope: CoroutineScope get() = screenScope ?: scope

    /** Starts screen-scoped suggestion work. */
    fun start() {
        if (screenJob?.isActive == true) return
        val job = SupervisorJob(scope.coroutineContext[Job])
        screenJob = job
        screenScope = CoroutineScope(scope.coroutineContext + job)
        restartSuggestions(activeScope)
    }

    /** Cancels screen-scoped suggestion work. */
    fun stop() {
        suggestionGeneration.incrementAndGet()
        suggestionJob?.cancel()
        suggestionJob = null
        screenScope?.cancel()
        screenScope = null
        screenJob?.cancel()
        screenJob = null
        state.update { it.copy(tmdbSearching = false) }
    }

    /** Restarts suggestions for the current query. */
    fun onQueryChanged() {
        restartSuggestions(activeScope)
    }

    /** Restarts suggestions after a source change. */
    fun onSourceSelected() {
        restartSuggestions(activeScope)
    }

    private fun restartSuggestions(screen: CoroutineScope) {
        suggestionJob?.cancel()
        val current = state.value
        if (!service.tmdbAvailable || current.source != SearchSource.TMDB) return
        val query = current.query.trim()
        if (query.length < SearchQueryRules.MIN_QUERY_LENGTH) {
            state.update {
                it.copy(
                    suggestions = emptyList(),
                    tmdbSearching = false,
                    tmdbSearchError = null,
                    tmdbAppliedQuery = "",
                )
            }
            return
        }
        if (query == current.tmdbAppliedQuery && current.suggestions.isNotEmpty()) return
        val token = suggestionGeneration.incrementAndGet()
        suggestionJob = screen.launch {
            try {
                delay(SUGGESTION_DEBOUNCE_MILLIS)
                if (token != suggestionGeneration.get()) return@launch
                state.update { it.copy(tmdbSearching = true, tmdbSearchError = null) }
                val outcome = service.loadSuggestions(query)
                if (token != suggestionGeneration.get()) return@launch
                when (outcome) {
                    is SearchSuggestionsOutcome.Success -> state.update {
                        it.copy(
                            suggestions = outcome.suggestions,
                            tmdbAppliedQuery = query,
                            tmdbSearchError = null,
                        )
                    }

                    is SearchSuggestionsOutcome.Failed -> state.update {
                        it.copy(tmdbSearchError = mapSuggestionError(outcome.error))
                    }
                }
            } finally {
                if (token == suggestionGeneration.get()) {
                    state.update { it.copy(tmdbSearching = false) }
                }
            }
        }
    }

    private fun mapSuggestionError(error: SearchFailure): MessageKey = when (error) {
        SearchFailure.UNREACHABLE -> MessageKey.TMDB_UNREACHABLE
        else -> MessageKey.TMDB_SEARCH_FAILED
    }
}
