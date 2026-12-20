package com.github.korurg.feature.title.domain

import com.github.korurg.feature.jackett.domain.SearchResult

/** Evaluations of one result page, its ordering and the best key for the badge. */
data class TitleReleaseRanking(
    /** Ordered. */
    val ordered: List<SearchResult>,
    /** Evaluations. */
    val evaluations: Map<String, TitleReleaseEvaluation>,
    /** Best key. */
    val bestKey: String?,
)
