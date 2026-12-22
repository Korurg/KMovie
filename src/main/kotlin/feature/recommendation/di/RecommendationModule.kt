package com.github.korurg.feature.recommendation.di

import com.github.korurg.di.recommendationWiringModule
import com.github.korurg.feature.recommendation.RecommendationSettingsService
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.ui.RecommendationSettingsStateHolder
import com.github.korurg.shared.ranking.ReleaseRankingPort
import org.koin.dsl.module

/** Release scoring and recommendation settings. */
fun recommendationModule() = module {
    includes(recommendationWiringModule())
    single { ReleaseRecommenderService(get(), get()) }
    single<ReleaseRankingPort> { get<ReleaseRecommenderService>() }
    single { RecommendationSettingsService(get(), get()) }
    single { RecommendationSettingsStateHolder(get(), get()) }
}
