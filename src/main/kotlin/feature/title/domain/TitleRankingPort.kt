package com.github.korurg.feature.title.domain

/** Ranking of release results, a port to the recommendation feature. */
interface TitleRankingPort {
    /** Builds the ranking profile and orders [TitleRankingRequest.results] for it. */
    suspend fun rank(request: TitleRankingRequest): TitleReleaseRanking
}
