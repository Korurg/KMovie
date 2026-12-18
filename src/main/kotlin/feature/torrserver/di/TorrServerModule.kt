package com.github.korurg.feature.torrserver.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.TorrentCleanupService
import com.github.korurg.feature.torrserver.TorrentsController
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.shared.coroutines.AppCoroutineScope
import com.github.korurg.shared.serialization.AppJson
import kotlinx.coroutines.CoroutineScope
import org.koin.dsl.module

/** The TorrServer container and the list screen that polls it. */
fun torrServerModule() = module {
    single<CoroutineScope> { AppCoroutineScope() }
    single { DockerCli(AppJson.network) }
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
    single { ReleaseTorrentRepository(get()) }
    single { TorrentsController(get(), get(), get(), get()) }
    single { TorrentCleanupService(get(), { get<ConfigurationService>().appConfig.torrServerConfig }, get()) }
}
