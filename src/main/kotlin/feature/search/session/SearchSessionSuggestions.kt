package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.feature.search.domain.SearchSuggestionsOutcome
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SUGGESTION_DEBOUNCE_MILLIS = 500L

internal fun SearchStateHolder.restartSuggestions(screen: CoroutineScope) {
    suggestionJob?.cancel()
    val current = mutableState.value
    if (!service.tmdbAvailable) return
    val query = current.query.trim()
    if (query.length < SearchQueryRules.MIN_QUERY_LENGTH) {
        mutableState.update {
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
            mutableState.update { it.copy(tmdbSearching = true, tmdbSearchError = null) }
            val outcome = service.loadSuggestions(query)
            if (token != suggestionGeneration.get()) return@launch
            when (outcome) {
                is SearchSuggestionsOutcome.Success -> mutableState.update {
                    it.copy(
                        suggestions = outcome.suggestions,
                        tmdbAppliedQuery = query,
                        tmdbSearchError = null,
                    )
                }

                is SearchSuggestionsOutcome.Failed -> mutableState.update {
                    it.copy(tmdbSearchError = mapSuggestionError(outcome.error))
                }
            }
        } finally {
            if (token == suggestionGeneration.get()) {
                mutableState.update { it.copy(tmdbSearching = false) }
            }
        }
    }
}

private fun mapSuggestionError(error: SearchFailure): MessageKey = when (error) {
    SearchFailure.UNREACHABLE -> MessageKey.TMDB_UNREACHABLE
    else -> MessageKey.TMDB_SEARCH_FAILED
}
