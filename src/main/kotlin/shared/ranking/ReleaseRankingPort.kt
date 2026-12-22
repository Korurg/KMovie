package com.github.korurg.shared.ranking

import com.github.korurg.shared.release.ReleaseSort
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.window.MonitorSize

/** Ranking contract shared by search and title card. */
interface ReleaseRankingPort {
    /** Builds the current ranking profile. */
    suspend fun profile(
        monitorSize: MonitorSize? = null,
        targetSeason: Int? = null,
        titleId: Long? = null,
    ): RecommendationProfile

    /** Evaluates and orders one page of releases. */
    fun rank(
        results: List<SearchResult>,
        sort: ReleaseSort,
        descending: Boolean,
        profile: RecommendationProfile,
    ): ReleaseRanking
}
