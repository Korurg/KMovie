package com.github.korurg.feature.title.domain

/** Outcome of a release search. */
sealed interface TitleSearchOutcome {
    /** Results were found and ranked. */
    data class Success(
        /** Releases with filter options. */
        val response: TitleReleaseResponse,
        /** Season the search was made for. */
        val responseSeason: Int?,
        /** Evaluations keyed by release key. */
        val evaluations: Map<String, TitleReleaseEvaluation>,
        /** Best key. */
        val bestKey: String?,
    ) : TitleSearchOutcome

    /** The search failed. */
    data class Failure(
        /** Error code. */
        val error: TitleSearchError,
    ) : TitleSearchOutcome
}
