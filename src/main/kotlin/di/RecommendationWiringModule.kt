package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.recommendation.domain.AudioRatingPort
import com.github.korurg.feature.recommendation.domain.SpeedMeasurePort
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.ranking.StudioPriority
import com.github.korurg.shared.speed.SpeedResult
import org.koin.dsl.module

/** Adapters wiring the recommendation ports to the audio and speed-test features. */
fun recommendationWiringModule() = module {
    single<AudioRatingPort> {
        val audio = get<AudioService>()
        val studioSettings = get<AudioStudioSettingsService>()
        object : AudioRatingPort {
            override fun studios(): List<StudioPriority> = studioSettings.studios().map { studio ->
                StudioPriority(studio.id, studio.canonicalName, studio.rating)
            }

            override fun preferredStudioId(titleId: Long): Long? = audio.preferredForTitle(titleId)?.id
        }
    }
    single<SpeedMeasurePort> {
        val speedTest = get<SpeedTestService>()
        object : SpeedMeasurePort {
            override suspend fun measure(url: String): SpeedResult = speedTest.measure(url)
        }
    }
}
