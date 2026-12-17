package com.github.korurg.feature.search.ui

import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation

/** Presentation flags of one search result card. */
data class SearchResultItemState(
    /** Whether adding. */
    val adding: Boolean,
    /** Evaluation. */
    val evaluation: ReleaseEvaluation?,
    /** Whether best. */
    val isBest: Boolean,
)
