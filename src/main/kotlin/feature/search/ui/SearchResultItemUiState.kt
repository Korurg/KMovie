package com.github.korurg.feature.search.ui

import com.github.korurg.shared.ranking.ReleaseEvaluation

/** Presentation flags of one search result card. */
data class SearchResultItemUiState(
    /** Whether adding. */
    val adding: Boolean,
    /** Evaluation. */
    val evaluation: ReleaseEvaluation?,
    /** Whether best. */
    val isBest: Boolean,
)
