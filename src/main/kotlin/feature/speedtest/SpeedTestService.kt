package com.github.korurg.feature.speedtest

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.SpeedResult
import io.ktor.client.HttpClient

/** Measures the connection against the configured (or explicitly chosen) target file. */
class SpeedTestService(
    private val configuration: ConfigurationService,
    private val meter: DownloadSpeedMeter,
    private val clientProvider: () -> HttpClient,
) {
    suspend fun measure(
        url: String = configuration.appConfig.recommendationConfig.speedTestUrl,
    ): SpeedResult {
        val target = url.trim()
        if (target.isEmpty()) return SpeedResult.Failed("speed test URL is not configured")
        return meter.measure(target, clientProvider())
    }
}
