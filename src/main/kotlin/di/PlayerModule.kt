package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.vlc.VlcLocator
import org.koin.dsl.module

fun playerModule() = module {
    single { WatchProgressRepository(get()) }
    single { VlcLocator() }
    single {
        PlaybackService(
            client = get(),
            progress = get(),
            scope = get(),
            executableProvider = { get<ConfigurationService>().appConfig.vlcConfig.executablePath },
        )
    }
}
