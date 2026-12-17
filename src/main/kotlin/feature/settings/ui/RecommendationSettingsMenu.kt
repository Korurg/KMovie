package com.github.korurg.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.speedtest.SpeedTestPresets
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.feature.speedtest.speedLimitFromMeasurement
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.shared.speed.formatSpeedSampleSeconds
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Settings of the best-release selection: the speed budget, where to measure it and
 * the preferred quality.
 *
 * The limit is saved as it is typed, like the other settings. A measurement does not
 * silently replace it: the result stays on screen until the user presses "Apply limit",
 * so one noisy test cannot change how releases are rated by itself.
 */
@Composable
fun RecommendationSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    speedTest: SpeedTestService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val saved = configurationService.appConfig.recommendationConfig

    var speedText by remember { mutableStateOf(saved.downloadSpeedMbps.toString()) }
    var presetId by remember {
        mutableStateOf(SpeedTestPresets.presetFor(saved.speedTestUrl)?.id ?: CUSTOM_PRESET_ID)
    }
    var customUrl by remember { mutableStateOf(saved.speedTestUrl) }
    var measuring by remember { mutableStateOf(false) }
    var measureGeneration by remember { mutableStateOf(0) }
    var measureJob by remember { mutableStateOf<Job?>(null) }
    var measured by remember { mutableStateOf<SpeedResult?>(null) }
    var limitApplied by remember { mutableStateOf(false) }
    var preferredQuality by remember {
        mutableStateOf(saved.preferredQuality?.takeIf { it != VideoQuality.UNKNOWN })
    }

    fun currentConfig(): RecommendationConfig = configurationService.appConfig.recommendationConfig

    fun save(next: RecommendationConfig) {
        val appConfig = configurationService.appConfig
        configurationService.save(appConfig = appConfig.copy(recommendationConfig = next))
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

    fun validUrl(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    val activeUrl = if (presetId == CUSTOM_PRESET_ID) {
        customUrl.trim()
    } else {
        SpeedTestPresets.all.firstOrNull { it.id == presetId }?.url.orEmpty()
    }
    val urlValid = validUrl(activeUrl)
    val parsedSpeed = speedText.toIntOrNull()
    val speedValid = parsedSpeed != null &&
        parsedSpeed in RecommendationConfig.MIN_DOWNLOAD_SPEED_MBPS..RecommendationConfig.MAX_DOWNLOAD_SPEED_MBPS
    val proposedLimit = measured?.let(::speedLimitFromMeasurement)

    SettingsPage(
        title = localizedText("recommendationSettings"),
        description = localizedText("recommendationSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("downloadSpeedSettings")) {
            SettingsItem(
                title = localizedText("downloadSpeedLimit"),
                description = localizedText("downloadSpeedLimitDescription"),
            ) {
                OutlinedTextField(
                    value = speedText,
                    onValueChange = { text ->
                        val digits = text.filter(Char::isDigit)
                        speedText = digits
                        val value = digits.toIntOrNull()
                        if (value != null &&
                            value in
                            RecommendationConfig.MIN_DOWNLOAD_SPEED_MBPS..RecommendationConfig.MAX_DOWNLOAD_SPEED_MBPS
                        ) {
                            save(currentConfig().copy(downloadSpeedMbps = value))
                        }
                    },
                    singleLine = true,
                    isError = !speedValid,
                    supportingText = if (!speedValid) {
                        { Text(localizedText("downloadSpeedInvalid")) }
                    } else {
                        null
                    },
                    label = { Text(localizedText("downloadSpeedLimitLabel")) },
                    modifier = Modifier.width(240.dp),
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("speedTestSource"),
                description = localizedText("speedTestSourceDescription"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingPicker(
                        options = SpeedTestPresets.all.map { preset ->
                            Choice(preset.id, localizedText(preset.titleKey))
                        } + Choice(CUSTOM_PRESET_ID, localizedText("speedTestCustom")),
                        selected = presetId,
                        onSelect = { id ->
                            presetId = id
                            invalidateMeasurement()
                            val nextUrl = if (id == CUSTOM_PRESET_ID) {
                                customUrl.trim().takeIf(::validUrl)
                            } else {
                                SpeedTestPresets.all.firstOrNull { it.id == id }?.url
                            }
                            if (nextUrl != null) {
                                save(currentConfig().copy(speedTestUrl = nextUrl))
                            }
                        },
                    )
                    if (presetId == CUSTOM_PRESET_ID) {
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { text ->
                                customUrl = text
                                invalidateMeasurement()
                                if (validUrl(text)) {
                                    save(currentConfig().copy(speedTestUrl = text.trim()))
                                }
                            },
                            label = { Text(localizedText("speedTestUrl")) },
                            placeholder = { Text(RecommendationConfig.DEFAULT_SPEED_TEST_URL) },
                            singleLine = true,
                            isError = customUrl.isNotBlank() && !urlValid,
                            supportingText = if (customUrl.isNotBlank() && !urlValid) {
                                { Text(localizedText("speedTestUrlInvalid")) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (activeUrl.isNotBlank()) {
                        Text(
                            text = activeUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            SettingsDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    enabled = !measuring && urlValid,
                    onClick = {
                        val generation = ++measureGeneration
                        val url = activeUrl
                        measureJob?.cancel()
                        measureJob = scope.launch {
                            measuring = true
                            measured = null
                            limitApplied = false
                            save(currentConfig().copy(speedTestUrl = url))
                            val result = try {
                                speedTest.measure(url)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                SpeedResult.Failed(e.message ?: e::class.simpleName)
                            }
                            if (generation == measureGeneration) {
                                measured = result
                                measuring = false
                                measureJob = null
                            }
                        }
                    },
                ) {
                    if (measuring) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(localizedText(if (measuring) "speedTestMeasuring" else "speedTest"))
                }
                if (proposedLimit != null) {
                    Button(
                        enabled = !limitApplied && !measuring,
                        onClick = {
                            speedText = proposedLimit.toString()
                            save(currentConfig().copy(downloadSpeedMbps = proposedLimit))
                            limitApplied = true
                        },
                    ) {
                        Text(localizedText("applySpeedLimit", "speed" to proposedLimit.toString()))
                    }
                }
            }
            measured?.let { result ->
                Text(
                    text = when (result) {
                        is SpeedResult.Measured -> localizedText(
                            "speedTestResult",
                            "speed" to formatMegabitsPerSecond(result.megabitsPerSecond),
                            "bytes" to formatSpeedSampleMegabytes(result.bytes),
                            "seconds" to formatSpeedSampleSeconds(result.millis),
                        )

                        is SpeedResult.Failed -> localizedText("speedTestFailed", "detail" to result.detail.orEmpty())
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result is SpeedResult.Measured) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        SettingsSection(title = localizedText("qualitySettings")) {
            SettingsItem(
                title = localizedText("preferredQuality"),
                description = localizedText("preferredQualityDescription"),
            ) {
                SettingPicker(
                    options = listOf<Choice<VideoQuality?>>(
                        Choice(null, localizedText("qualityAny")),
                        Choice(VideoQuality.P720, VideoQuality.P720.label),
                        Choice(VideoQuality.P1080, VideoQuality.P1080.label),
                        Choice(VideoQuality.P1440, localizedText("quality2k")),
                        Choice(VideoQuality.P2160, localizedText("quality4k")),
                    ),
                    selected = preferredQuality,
                    onSelect = { next ->
                        preferredQuality = next
                        save(currentConfig().copy(preferredQuality = next))
                    },
                )
            }
        }
    }
}

private const val CUSTOM_PRESET_ID = "custom"
