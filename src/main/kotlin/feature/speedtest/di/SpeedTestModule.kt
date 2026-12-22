package com.github.korurg.feature.speedtest.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.speed.DownloadSpeedMeter
import org.koin.dsl.module

/** Connection speed test: direct client, shared download meter. */
fun speedTestModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val factory = get<HttpClientFactory>()
        SpeedTestService(
            configuration = configuration,
            meter = get<DownloadSpeedMeter>(),
            clientProvider = { factory.direct(expectSuccess = false) },
        )
    }
}
