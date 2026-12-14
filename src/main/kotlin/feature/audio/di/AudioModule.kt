package com.github.korurg.feature.audio.di

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.feature.audio.AudioService
import org.koin.dsl.module

fun audioModule() = module {
    single { AudioStudioRepository(get()) }
    single { TitleAudioPreferenceRepository(get()) }
    single { AudioService(get(), get()) }
}
