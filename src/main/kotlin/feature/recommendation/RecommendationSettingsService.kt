package com.github.korurg.feature.recommendation

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.recommendation.domain.RecommendationSettingsSnapshot
import com.github.korurg.feature.recommendation.domain.SpeedMeasurePort
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.video.VideoQuality
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/** Reads and writes recommendation settings and runs speed measurements through a port. */
class RecommendationSettingsService(
    private val configuration: ConfigurationService,
    private val speedMeasure: SpeedMeasurePort,
) {
    /** Current settings snapshot. */
    fun snapshot(): RecommendationSettingsSnapshot {
        val config = configuration.appConfig.recommendationConfig
        return RecommendationSettingsSnapshot(
            downloadSpeedMbps = config.downloadSpeedMbps,
            speedTestUrl = config.speedTestUrl,
            preferredQuality = config.preferredQuality,
        )
    }

    /** Saves the download speed budget. */
    fun saveDownloadSpeedMbps(value: Int) {
        save(currentConfig().copy(downloadSpeedMbps = value))
    }

    /** Saves the speed test target URL. */
    fun saveSpeedTestUrl(url: String) {
        save(currentConfig().copy(speedTestUrl = url))
    }

    /** Saves the preferred quality; `null` means any quality. */
    fun savePreferredQuality(quality: VideoQuality?) {
        save(currentConfig().copy(preferredQuality = quality))
    }

    /** Runs one measurement, mapping an unexpected failure to [SpeedResult.Failed]. */
    suspend fun measure(url: String): SpeedResult {
        val result = runCatchingCancellable { speedMeasure.measure(url) }
            .onFailure { logger.error(it) { "speedtest: measurement failed unexpectedly" } }
            .getOrElse { error -> SpeedResult.Failed(error.message ?: error::class.simpleName) }
        when (result) {
            is SpeedResult.Measured ->
                logger.info { "speedtest: measured ${result.bytes} bytes in ${result.millis} ms" }

            is SpeedResult.Failed -> logger.debug { "speedtest: measurement failed" }
        }
        return result
    }

    private fun currentConfig(): RecommendationConfig = configuration.appConfig.recommendationConfig

    private fun save(next: RecommendationConfig) {
        val appConfig = configuration.appConfig
        configuration.save(appConfig = appConfig.copy(recommendationConfig = next))
    }
}
