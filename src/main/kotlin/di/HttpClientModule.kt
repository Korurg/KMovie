package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.proxy.HostClassifier
import com.github.korurg.proxy.HttpClientFactory
import com.github.korurg.proxy.ProxyHealthService
import com.github.korurg.proxy.ProxyRouter
import com.github.korurg.proxy.RouteLearningStore
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json
import org.koin.dsl.module
import org.koin.dsl.onClose
import java.nio.file.Path

/**
 * HTTP clients and the proxy layer that routes them.
 *
 * `HttpClient` is provided as one routed client whose route is decided per request; clients
 * that need a pinned route (settings checks, speed measurement) ask [HttpClientFactory].
 * Every engine carries its own selector, so a stray `-Dhttps.proxyHost` cannot route traffic
 * behind the app's back.
 */
fun httpClientModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val learning = RouteLearningStore(
            config = { configuration.appConfig.proxyConfig },
            classifier = { HostClassifier(configuration.appConfig.proxyConfig.excludePatterns) },
            statePath = Path.of(configuration.paths.resolve(RouteLearningStore.STATE_FILE_NAME)),
            json = get<Json>(),
        )
        ProxyRouter(configuration, learning)
    }
    single { HttpClientFactory(get()) } onClose { it?.close() }
    single { ProxyHealthService(get(), get(), get()) }

    /** The client every API client uses: route decided per request by the selector. */
    single {
        // Every engine we create carries its own selector, so a JVM-wide -Dhttps.proxyHost
        // cannot route a request behind the app's back.
        get<HttpClientFactory>().routed()
    } onClose { it?.close() }
}
