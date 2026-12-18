package com.github.korurg.feature.speedtest

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.SpeedResult
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient

private val logger = KotlinLogging.logger {}

/** Measures the connection against the configured (or explicitly chosen) target file. */
class SpeedTestService(
    private val configuration: ConfigurationService,
    private val meter: DownloadSpeedMeter,
    private val clientProvider: () -> HttpClient,
) {
    suspend fun measure(url: String = configuration.appConfig.recommendationConfig.speedTestUrl): SpeedResult {
        val target = url.trim()
        if (target.isEmpty()) {
            logger.warn { "speedtest: URL is not configured" }
            return SpeedResult.Failed("speed test URL is not configured")
        }
        logger.debug { "speedtest: starting measurement" }
        return meter.measure(target, clientProvider())
    }
}
