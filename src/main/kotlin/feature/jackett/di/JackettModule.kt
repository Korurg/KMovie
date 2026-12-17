package com.github.korurg.feature.jackett.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.jackett.FlareSolverrClient
import com.github.korurg.feature.jackett.JackettDockerClients
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.JackettNativeClient
import com.github.korurg.feature.jackett.JackettServerConfigFile
import com.github.korurg.feature.jackett.SearchService
import org.koin.dsl.module

fun jackettModule() = module {
    single { JackettNativeClient(get(), get()) }
    single { FlareSolverrClient(get(), get()) }
    single { JackettServerConfigFile(get()) }
    single {
        JackettDockerService(
            docker = get<DockerCli>(),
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
}
