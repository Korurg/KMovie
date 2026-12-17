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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.speedtest.SpeedTestPresets
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.shared.speed.formatSpeedSampleSeconds
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.localizedText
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
    val state = remember(configurationService, speedTest, scope) {
        RecommendationSettingsState(configurationService, speedTest, scope)
    }
    SettingsPage(
        title = localizedText("recommendationSettings"),
        description = localizedText("recommendationSettingsDescription"),
    ) {
        DownloadSpeedSection(state)
        QualitySection(state)
    }
}

@Composable
private fun DownloadSpeedSection(state: RecommendationSettingsState) {
    SettingsSection(title = localizedText("downloadSpeedSettings")) {
        SpeedLimitField(state)
        SettingsDivider()
        SpeedTestSourceSection(state)
        SettingsDivider()
        SpeedTestControls(state)
        SpeedTestResult(state)
    }
}

@Composable
private fun SpeedLimitField(state: RecommendationSettingsState) {
    SettingsItem(
        title = localizedText("downloadSpeedLimit"),
        description = localizedText("downloadSpeedLimitDescription"),
    ) {
        OutlinedTextField(
            value = state.speedText,
            onValueChange = state::updateSpeedText,
            singleLine = true,
            isError = !state.speedValid,
            supportingText = if (!state.speedValid) {
                { Text(localizedText("downloadSpeedInvalid")) }
            } else {
                null
            },
            label = { Text(localizedText("downloadSpeedLimitLabel")) },
            modifier = Modifier.width(240.dp),
        )
    }
}

@Composable
private fun SpeedTestSourceSection(state: RecommendationSettingsState) {
    SettingsItem(
        title = localizedText("speedTestSource"),
        description = localizedText("speedTestSourceDescription"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingPicker(
                options = SpeedTestPresets.all.map { preset ->
                    Choice(preset.id, localizedText(preset.titleKey))
                } + Choice(CUSTOM_PRESET_ID, localizedText("speedTestCustom")),
                selected = state.presetId,
                onSelect = state::selectPreset,
            )
            if (state.presetId == CUSTOM_PRESET_ID) {
                CustomSpeedTestUrlField(state)
            } else if (state.activeUrl.isNotBlank()) {
                Text(
                    text = state.activeUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CustomSpeedTestUrlField(state: RecommendationSettingsState) {
    OutlinedTextField(
        value = state.customUrl,
        onValueChange = state::updateCustomUrl,
        label = { Text(localizedText("speedTestUrl")) },
        placeholder = { Text(RecommendationConfig.DEFAULT_SPEED_TEST_URL) },
        singleLine = true,
        isError = state.customUrl.isNotBlank() && !state.urlValid,
        supportingText = if (state.customUrl.isNotBlank() && !state.urlValid) {
            { Text(localizedText("speedTestUrlInvalid")) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SpeedTestControls(state: RecommendationSettingsState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            enabled = !state.measuring && state.urlValid,
            onClick = state::measure,
        ) {
            if (state.measuring) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(localizedText(if (state.measuring) "speedTestMeasuring" else "speedTest"))
        }
        state.proposedLimit?.let { limit ->
            Button(
                enabled = !state.limitApplied && !state.measuring,
                onClick = state::applyProposedLimit,
            ) {
                Text(localizedText("applySpeedLimit", "speed" to limit.toString()))
            }
        }
    }
}

@Composable
private fun SpeedTestResult(state: RecommendationSettingsState) {
    state.measured?.let { result ->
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

@Composable
private fun QualitySection(state: RecommendationSettingsState) {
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
                selected = state.preferredQuality,
                onSelect = state::updatePreferredQuality,
            )
        }
    }
}
