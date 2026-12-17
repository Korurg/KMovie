package com.github.korurg.feature.recommendation.domain

import com.github.korurg.feature.jackett.domain.SearchResult

/** Evaluations of one result page, its ordering and the best key for the badge. */
data class ReleaseRanking(
    /** Ordered. */
    val ordered: List<SearchResult>,
    /** Evaluations. */
    val evaluations: Map<String, ReleaseEvaluation>,
    /** Best key. */
    val bestKey: String?,
)
