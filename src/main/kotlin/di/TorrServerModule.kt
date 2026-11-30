package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.TorrentCleanupService
import com.github.korurg.torrserver.TorrentsController
import com.github.korurg.torrserver.TorrServerService
import com.github.korurg.docker.DockerCli
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.ui.LanguageState
import com.github.korurg.ui.search.SearchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module

fun torrServerModule() = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    single { DockerCli(get()) }
    single {
        TorrServerClient(
            client = get(),
            json = get(),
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
    single {
        TorrentAddService(
            client = get(),
            repository = get(),
            tmdbRepository = get(),
            language = { get<LanguageState>().language },
        )
    }
    single { TorrentsController(get(), get(), get(), get()) }
    single { TorrentCleanupService(get(), { get<ConfigurationService>().appConfig.torrServerConfig }, get()) }
    // Hoisted above the screen switcher, so the search survives navigation.
    single { SearchState() }
}
