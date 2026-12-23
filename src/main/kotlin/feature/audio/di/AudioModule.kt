package com.github.korurg.feature.audio.di

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.audio.ui.AudioSettingsStateHolder
import org.koin.dsl.module

fun audioModule() = module {
    single { AudioStudioRepository(get()) }
    single { TitleAudioPreferenceRepository(get()) }
    single { AudioStudioSettingsService(get()) }
    single { AudioService(get(), get()) }
    single { AudioSettingsStateHolder(get()) }
}
