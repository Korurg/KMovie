package com.github.korurg.shared.ranking

import com.github.korurg.shared.release.SearchResult

/** Evaluations of one result page, its ordering and the best key for the badge. */
data class ReleaseRanking(
    /** Ordered. */
    val ordered: List<SearchResult>,
    /** Evaluations. */
    val evaluations: Map<String, ReleaseEvaluation>,
    /** Best key. */
    val bestKey: String?,
)
