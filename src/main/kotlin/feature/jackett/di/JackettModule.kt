package com.github.korurg.feature.jackett.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.docker.DockerNetworkService
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.client.FlareSolverrClient
import com.github.korurg.feature.jackett.client.JackettDockerClients
import com.github.korurg.feature.jackett.client.JackettNativeClient
import com.github.korurg.feature.jackett.client.JackettServerConfigFile
import com.github.korurg.feature.jackett.ui.JackettSettingsStateHolder
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module

fun jackettModule() = module {
    single { JackettNativeClient(get(), AppJson.network) }
    single { FlareSolverrClient(get(), AppJson.network) }
    single { JackettServerConfigFile(AppJson.file) }
    single {
        JackettDockerService(
            docker = get<DockerService>(),
            network = get<DockerNetworkService>(),
            configuration = get<ConfigurationService>(),
            clients = JackettDockerClients(
                nativeClient = get(),
                flareSolverrClient = get(),
                serverConfigFile = get(),
            ),
            scope = get(),
        )
    }
    single { SearchService(get<ConfigurationService>(), get<JackettNativeClient>(), get<JackettDockerService>()) }
    single { JackettSettingsStateHolder(get(), get(), get()) }
}
