package com.github.korurg.feature.search.domain

import com.github.korurg.shared.window.MonitorSize

/** Ranking adapter; the search feature only knows its own models. */
interface SearchRankingPort {
    /** Builds the current ranking profile. */
    suspend fun profile(
        monitorSize: MonitorSize? = null,
        targetSeason: Int? = null,
        titleId: Long? = null,
    ): SearchRankingProfile

    /** Evaluates and orders one page of releases. */
    fun rank(
        results: List<SearchRelease>,
        sort: SearchSortOption,
        descending: Boolean,
        profile: SearchRankingProfile,
    ): SearchReleaseRanking
}
