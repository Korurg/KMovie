package com.github.korurg.feature.search.domain

import com.github.korurg.shared.ranking.ReleaseEvaluation

/** Outcome of one Jackett search and ranking run. */
sealed interface SearchSearchOutcome {
    /** Results were loaded and ranked. */
    data class Success(
        /** Response with ordered items and filter options. */
        val response: SearchResponse,
        /** Evaluations keyed by release key. */
        val evaluations: Map<String, ReleaseEvaluation>,
        /** Best release key. */
        val bestKey: String?,
    ) : SearchSearchOutcome

    /** Search failed; the holder maps [error] to a message key. */
    data class Failed(
        /** Failure kind. */
        val error: SearchFailure,
    ) : SearchSearchOutcome
}
