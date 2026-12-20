package com.github.korurg.feature.search.domain

/** Outcome of loading TMDB suggestions. */
sealed interface SearchSuggestionsOutcome {
    /** Suggestions for the query. */
    data class Success(
        /** Suggestions. */
        val suggestions: List<SearchSuggestion>,
    ) : SearchSuggestionsOutcome

    /** Suggestion search failed; the holder maps [error] to a message key. */
    data class Failed(
        /** Failure kind. */
        val error: SearchFailure,
    ) : SearchSuggestionsOutcome
}
