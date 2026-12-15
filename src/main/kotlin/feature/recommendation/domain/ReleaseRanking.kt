package com.github.korurg.feature.recommendation.domain

import com.github.korurg.feature.jackett.domain.SearchResult

/** Evaluations of one result page, its ordering and the best key for the badge. */
data class ReleaseRanking(
    val ordered: List<SearchResult>,
    val evaluations: Map<String, ReleaseEvaluation>,
    val bestKey: String?,
)
