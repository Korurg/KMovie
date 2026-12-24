package com.github.korurg.feature.ai.di

import com.github.korurg.feature.ai.ui.AiSettingsStateHolder
import org.koin.dsl.module

/** AI settings screen. */
fun aiModule() = module {
    single { AiSettingsStateHolder(get()) }
}
