package com.github.korurg.feature.speedtest.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.proxy.HttpClientFactory
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.speed.DownloadSpeedMeter
import org.koin.dsl.module

/** Connection speed test: direct client, shared download meter. */
fun speedTestModule() = module {
    single {
        val factory = get<HttpClientFactory>()
        val configuration = get<ConfigurationService>()
        SpeedTestService(
            configuration = configuration,
            meter = get<DownloadSpeedMeter>(),
            clientProvider = { factory.direct(expectSuccess = false) },
        )
    }
}
