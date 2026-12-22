package com.github.korurg.feature.update.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.client.GitHubReleaseClient
import com.github.korurg.feature.update.client.UpdateInstaller
import com.github.korurg.feature.update.client.UpdatePackageDownloader
import com.github.korurg.feature.update.ui.UpdatesSettingsStateHolder
import com.github.korurg.shared.serialization.AppJson
import io.ktor.client.HttpClient
import org.koin.dsl.module

/** Update check, package download and restart. */
fun updateModule() = module {
    single { GitHubReleaseClient(get<HttpClient>(), AppJson.network) }
    single { UpdatePackageDownloader(get<HttpClient>()) }
    single { UpdateInstaller() }
    single {
        UpdateService(
            configuration = get<ConfigurationService>(),
            releaseClient = get<GitHubReleaseClient>(),
            downloader = get<UpdatePackageDownloader>(),
            installer = get<UpdateInstaller>(),
            scope = get(),
        )
    }
    single { UpdatesSettingsStateHolder(get(), get(), get()) }
}
