package com.github.korurg.feature.settings.di

import com.github.korurg.feature.settings.ui.GeneralSettingsStateHolder
import org.koin.dsl.module

/** Settings screens owned by the settings feature. */
fun settingsModule() = module {
    single { GeneralSettingsStateHolder(get(), get()) }
}
