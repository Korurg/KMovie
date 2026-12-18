package com.github.korurg.feature.settings.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.speedtest.SpeedTestPresets
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.feature.speedtest.speedLimitFromMeasurement
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.video.VideoQuality
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

internal const val CUSTOM_PRESET_ID = "custom"

/** Hoisted state and actions of the recommendation settings screen. */
class RecommendationSettingsState(
    private val configurationService: ConfigurationService,
    private val speedTest: SpeedTestService,
    private val scope: CoroutineScope,
) {
    private val saved = configurationService.appConfig.recommendationConfig

    /** Speed text. */
    var speedText by mutableStateOf(saved.downloadSpeedMbps.toString())

    /** Preset ID. */
    var presetId by mutableStateOf(SpeedTestPresets.presetFor(saved.speedTestUrl)?.id ?: CUSTOM_PRESET_ID)

    /** Custom URL. */
    var customUrl by mutableStateOf(saved.speedTestUrl)

    /** Measuring. */
    var measuring by mutableStateOf(false)
    private var measureGeneration by mutableStateOf(0)
    private var measureJob by mutableStateOf<Job?>(null)

    /** Measured. */
    var measured by mutableStateOf<SpeedResult?>(null)

    /** Limit applied. */
    var limitApplied by mutableStateOf(false)

    /** Preferred quality. */
    var preferredQuality by mutableStateOf(saved.preferredQuality?.takeIf { it != VideoQuality.UNKNOWN })

    /** Active URL. */
    val activeUrl: String
        get() = if (presetId == CUSTOM_PRESET_ID) {
            customUrl.trim()
        } else {
            SpeedTestPresets.all.firstOrNull { it.id == presetId }?.url.orEmpty()
        }

    /** Whether uRL valid. */
    val urlValid: Boolean get() = validUrl(activeUrl)

    /** Whether speed valid. */
    val speedValid: Boolean
        get() {
            val parsed = speedText.toIntOrNull() ?: return false
            return parsed in RecommendationConfig.MIN_DOWNLOAD_SPEED_MBPS..RecommendationConfig.MAX_DOWNLOAD_SPEED_MBPS
        }

    /** Proposed limit. */
    val proposedLimit: Int? get() = measured?.let(::speedLimitFromMeasurement)

    private fun currentConfig(): RecommendationConfig = configurationService.appConfig.recommendationConfig

    private fun save(next: RecommendationConfig) {
        val appConfig = configurationService.appConfig
        configurationService.save(appConfig = appConfig.copy(recommendationConfig = next))
    }

    fun updateSpeedText(text: String) {
        val digits = text.filter(Char::isDigit)
        speedText = digits
        val value = digits.toIntOrNull() ?: return
        if (value in RecommendationConfig.MIN_DOWNLOAD_SPEED_MBPS..RecommendationConfig.MAX_DOWNLOAD_SPEED_MBPS) {
            save(currentConfig().copy(downloadSpeedMbps = value))
        }
    }

    fun selectPreset(id: String) {
        presetId = id
        invalidateMeasurement()
        val nextUrl = if (id == CUSTOM_PRESET_ID) {
            customUrl.trim().takeIf(::validUrl)
        } else {
            SpeedTestPresets.all.firstOrNull { it.id == id }?.url
        }
        if (nextUrl != null) save(currentConfig().copy(speedTestUrl = nextUrl))
    }

    fun updateCustomUrl(text: String) {
        customUrl = text
        invalidateMeasurement()
        if (validUrl(text)) save(currentConfig().copy(speedTestUrl = text.trim()))
    }

    /** Drops the current measurement and stops its download; a late result is ignored. */
    fun invalidateMeasurement() {
        measureJob?.cancel()
        measureJob = null
        measureGeneration++
        measuring = false
        measured = null
        limitApplied = false
    }

    fun measure() {
        val generation = ++measureGeneration
        val url = activeUrl
        measureJob?.cancel()
        measureJob = scope.launch {
            measuring = true
            measured = null
            limitApplied = false
            save(currentConfig().copy(speedTestUrl = url))
            val result = runCatchingCancellable { speedTest.measure(url) }.getOrElse { error ->
                logger.error(error) { "speedtest: measurement failed unexpectedly" }
                SpeedResult.Failed(error.message ?: error::class.simpleName)
            }
            when (result) {
                is SpeedResult.Measured ->
                    logger.info { "speedtest: measured ${result.bytes} bytes in ${result.millis} ms" }

                is SpeedResult.Failed -> logger.debug { "speedtest: measurement failed" }
            }
            if (generation == measureGeneration) {
                measured = result
                measuring = false
                measureJob = null
            }
        }
    }

    fun applyProposedLimit() {
        val limit = proposedLimit ?: return
        speedText = limit.toString()
        save(currentConfig().copy(downloadSpeedMbps = limit))
        limitApplied = true
    }

    fun updatePreferredQuality(next: VideoQuality?) {
        preferredQuality = next
        save(currentConfig().copy(preferredQuality = next))
    }

    private fun validUrl(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }
}
