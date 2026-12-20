package com.github.korurg.feature.playback.di

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.playback.ResumePointsService
import com.github.korurg.feature.playback.VlcSettingsService
import com.github.korurg.feature.playback.client.VlcLocator
import com.github.korurg.feature.playback.ui.VlcSettingsStateHolder
import org.koin.dsl.module

fun playerModule() = module {
    single { WatchProgressRepository(get()) }
    single { ResumePointsService(get()) }
    single { VlcLocator() }
    single { VlcSettingsService(get(), get()) }
    single { VlcSettingsStateHolder(get(), get()) }
}
