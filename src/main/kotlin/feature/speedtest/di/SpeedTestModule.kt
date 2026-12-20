package com.github.korurg.feature.speedtest.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.proxy.ProxyClientService
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.speed.DownloadSpeedMeter
import org.koin.dsl.module

/** Connection speed test: direct client, shared download meter. */
fun speedTestModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val proxyClient = get<ProxyClientService>()
        SpeedTestService(
            configuration = configuration,
            meter = get<DownloadSpeedMeter>(),
            clientProvider = { proxyClient.direct(expectSuccess = false) },
        )
    }
}
