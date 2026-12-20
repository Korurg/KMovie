package com.github.korurg.feature.search.domain

/** Evaluations of one result page, its ordering and the best key for the badge. */
data class SearchReleaseRanking(
    /** Ordered. */
    val ordered: List<SearchRelease>,
    /** Evaluations. */
    val evaluations: Map<String, SearchReleaseEvaluation>,
    /** Best key. */
    val bestKey: String?,
)
