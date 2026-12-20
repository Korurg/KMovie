package com.github.korurg.feature.torrserver.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.torrserver.TorrServerApiService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.TorrentCleanupService
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.ui.TorrServerSettingsStateHolder
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module

/** The TorrServer container, its settings and the cleanup loop. */
fun torrServerModule() = module {
    single {
        TorrServerClient(
            client = get(),
            json = AppJson.network,
            baseUrlProvider = {
                "http://127.0.0.1:${get<ConfigurationService>().appConfig.torrServerConfig.port}"
            },
        )
    }
    single(createdAtStart = true) {
        TorrServerService(
            docker = get(),
            client = get(),
            configuration = get(),
            scope = get(),
        )
    }
    single {
        TorrServerSettingsStateHolder(
            configurationService = get(),
            service = get(),
            scope = get(),
        )
    }
    single { TorrServerApiService(get()) }
    single { TorrentCleanupService(get(), { get<ConfigurationService>().appConfig.torrServerConfig }, get()) }
}
