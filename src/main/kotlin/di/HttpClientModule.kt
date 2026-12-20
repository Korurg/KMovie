package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.proxy.ProxyClientService
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.di.proxyModule
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.speed.DownloadSpeedMeter
import org.koin.dsl.module
import org.koin.dsl.onClose
import java.nio.file.Path

/**
 * HTTP clients and the proxy layer that routes them.
 *
 * `HttpClient` is provided as one routed client whose route is decided per request; clients
 * that need a pinned route (settings checks, speed measurement) ask [ProxyClientService].
 * Every engine carries its own selector, so a stray `-Dhttps.proxyHost` cannot route traffic
 * behind the app's back.
 */
fun httpClientModule() = module {
    includes(proxyModule())
    single {
        val configuration = get<ConfigurationService>()
        val learning = RouteLearningStore(
            config = { configuration.appConfig.proxyConfig },
            classifier = { HostClassifier(configuration.appConfig.proxyConfig.excludePatterns) },
            statePath = Path.of(configuration.paths.resolve(RouteLearningStore.STATE_FILE_NAME)),
            json = AppJson.cache,
        )
        ProxyRouter(configuration, learning)
    }
    single { HttpClientFactory(get()) } onClose { it?.close() }
    single { ProxyClientService(get()) }
    single { DownloadSpeedMeter() }
    single { ProxyHealthService(get(), get(), get(), get()) }

    // The client every API client uses: route decided per request by the selector.
    //
    // The factory owns it and closes it in [HttpClientFactory.close], so this
    // registration does not add a second `onClose`: closing the same engine twice is
    // at best redundant and at worst a race with requests still finishing.
    single {
        // Every engine we create carries its own selector, so a JVM-wide -Dhttps.proxyHost
        // cannot route a request behind the app's back.
        get<ProxyClientService>().routed()
    }
}
