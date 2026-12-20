package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.domain.SearchReleaseEvaluation

/** Presentation flags of one search result card. */
data class SearchResultItemUiState(
    /** Whether adding. */
    val adding: Boolean,
    /** Evaluation. */
    val evaluation: SearchReleaseEvaluation?,
    /** Whether best. */
    val isBest: Boolean,
)
