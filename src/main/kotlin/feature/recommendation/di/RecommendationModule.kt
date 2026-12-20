package com.github.korurg.feature.recommendation.di

import com.github.korurg.di.recommendationWiringModule
import com.github.korurg.feature.recommendation.RecommendationSettingsService
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.ui.RecommendationSettingsStateHolder
import org.koin.dsl.module

/** Release scoring and recommendation settings. */
fun recommendationModule() = module {
    includes(recommendationWiringModule())
    single { ReleaseRecommenderService(get(), get()) }
    single { RecommendationSettingsService(get(), get()) }
    single { RecommendationSettingsStateHolder(get(), get()) }
}
