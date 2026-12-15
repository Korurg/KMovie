package com.github.korurg.feature.recommendation.di

import com.github.korurg.feature.recommendation.ReleaseRecommender
import org.koin.dsl.module

/** Release scoring: pure rules plus the service that supplies settings and audio ratings. */
fun recommendationModule() = module {
    single { ReleaseRecommender(get(), get()) }
}
