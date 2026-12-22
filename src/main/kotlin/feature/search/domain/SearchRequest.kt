package com.github.korurg.feature.search.domain

import com.github.korurg.shared.ranking.RecommendationProfile

/** One Jackett search request with the ranking profile of its run. */
data class SearchRequest(
    /** Query text. */
    val query: String,
    /** Active filters. */
    val filters: SearchFilters,
    /** Sort option. */
    val sort: SearchSortOption,
    /** Descending order. */
    val descending: Boolean,
    /** Refresh generation. */
    val generation: Int,
    /** Ranking profile, when the recommender is available. */
    val profile: RecommendationProfile? = null,
)
