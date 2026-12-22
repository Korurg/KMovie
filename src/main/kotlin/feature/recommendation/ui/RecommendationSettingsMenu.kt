package com.github.korurg.feature.recommendation.ui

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.speed.DEFAULT_SPEED_TEST_URL
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.SpeedTestPresets
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.shared.speed.formatSpeedSampleSeconds
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingPicker
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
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
fun RecommendationSettingsMenu() {
    val stateHolder: RecommendationSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    val actions = remember(stateHolder) {
        object : RecommendationSettingsActions {
            override fun onSpeedTextChanged(text: String) = stateHolder.updateSpeedText(text)

            override fun onPresetSelected(id: String) = stateHolder.selectPreset(id)

            override fun onCustomUrlChanged(text: String) = stateHolder.updateCustomUrl(text)

            override fun onMeasure() = stateHolder.measure()

            override fun onApplyProposedLimit() = stateHolder.applyProposedLimit()

            override fun onPreferredQualitySelected(quality: VideoQuality?) =
                stateHolder.updatePreferredQuality(quality)
        }
    }
    RecommendationSettingsContent(state, actions)
}

@Composable
private fun RecommendationSettingsContent(
    state: RecommendationSettingsUiState,
    actions: RecommendationSettingsActions,
) {
    SettingsPage(
        title = localizedText("recommendationSettings"),
        description = localizedText("recommendationSettingsDescription"),
    ) {
        SettingsErrorMessage(state.messageKey)
        DownloadSpeedSection(state, actions)
        QualitySection(state, actions::onPreferredQualitySelected)
    }
}

@Composable
private fun DownloadSpeedSection(state: RecommendationSettingsUiState, actions: RecommendationSettingsActions) {
    SettingsSection(title = localizedText("downloadSpeedSettings")) {
        SpeedLimitField(state, actions::onSpeedTextChanged)
        SettingsDivider()
        SpeedTestSourceSection(state, actions::onPresetSelected, actions::onCustomUrlChanged)
        SettingsDivider()
        SpeedTestControls(state, actions::onMeasure, actions::onApplyProposedLimit)
        SpeedTestResult(state)
    }
}

@Composable
private fun SpeedLimitField(state: RecommendationSettingsUiState, onSpeedTextChanged: (String) -> Unit) {
    SettingsItem(
        title = localizedText("downloadSpeedLimit"),
        description = localizedText("downloadSpeedLimitDescription"),
    ) {
        OutlinedTextField(
            value = state.speedText,
            onValueChange = onSpeedTextChanged,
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
private fun SpeedTestSourceSection(
    state: RecommendationSettingsUiState,
    onPresetSelected: (String) -> Unit,
    onCustomUrlChanged: (String) -> Unit,
) {
    SettingsItem(
        title = localizedText("speedTestSource"),
        description = localizedText("speedTestSourceDescription"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingPicker(
                options = SpeedTestPresets.all.map { preset ->
                    Choice(preset.id, localizedText(preset.titleKey))
                } + Choice(
                    RecommendationSettingsUiState.CUSTOM_PRESET_ID,
                    localizedText("speedTestCustom"),
                ),
                selected = state.presetId,
                onSelect = onPresetSelected,
            )
            if (state.presetId == RecommendationSettingsUiState.CUSTOM_PRESET_ID) {
                CustomSpeedTestUrlField(state, onCustomUrlChanged)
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
private fun CustomSpeedTestUrlField(state: RecommendationSettingsUiState, onCustomUrlChanged: (String) -> Unit) {
    OutlinedTextField(
        value = state.customUrl,
        onValueChange = onCustomUrlChanged,
        label = { Text(localizedText("speedTestUrl")) },
        placeholder = { Text(DEFAULT_SPEED_TEST_URL) },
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
private fun SpeedTestControls(
    state: RecommendationSettingsUiState,
    onMeasure: () -> Unit,
    onApplyProposedLimit: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            enabled = !state.measuring && state.urlValid,
            onClick = onMeasure,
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
                onClick = onApplyProposedLimit,
            ) {
                Text(localizedText("applySpeedLimit", "speed" to limit.toString()))
            }
        }
    }
}

@Composable
private fun SpeedTestResult(state: RecommendationSettingsUiState) {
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
private fun QualitySection(state: RecommendationSettingsUiState, onPreferredQualitySelected: (VideoQuality?) -> Unit) {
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
                onSelect = onPreferredQualitySelected,
            )
        }
    }
}
