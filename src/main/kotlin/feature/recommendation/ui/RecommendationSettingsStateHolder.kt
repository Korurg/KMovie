package com.github.korurg.feature.recommendation.ui

import com.github.korurg.feature.recommendation.RecommendationSettingsService
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.speed.MAX_DOWNLOAD_SPEED_MBPS
import com.github.korurg.shared.speed.MIN_DOWNLOAD_SPEED_MBPS
import com.github.korurg.shared.speed.SpeedTestPresets
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Hoisted state and actions of the recommendation settings screen. */
class RecommendationSettingsStateHolder(
    private val service: RecommendationSettingsService,
    private val scope: CoroutineScope,
) {
    private val initial = service.snapshot()

    private val _state = MutableStateFlow(
        RecommendationSettingsUiState(
            speedText = initial.downloadSpeedMbps.toString(),
            presetId = SpeedTestPresets.presetFor(initial.speedTestUrl)?.id
                ?: RecommendationSettingsUiState.CUSTOM_PRESET_ID,
            customUrl = initial.speedTestUrl,
            preferredQuality = initial.preferredQuality?.takeIf { it != VideoQuality.UNKNOWN },
        ),
    )

    /** Current state. */
    val state: StateFlow<RecommendationSettingsUiState> = _state.asStateFlow()

    private var measureGeneration = 0
    private var measureJob: Job? = null

    /** Updates the download speed draft and saves it when it is inside the valid range. */
    fun updateSpeedText(text: String) {
        val digits = text.filter(Char::isDigit)
        _state.update { it.copy(speedText = digits) }
        val value = digits.toIntOrNull() ?: return
        if (value in MIN_DOWNLOAD_SPEED_MBPS..MAX_DOWNLOAD_SPEED_MBPS) {
            recordSave(service.saveDownloadSpeedMbps(value))
        }
    }

    /** Selects a speed test preset and saves its URL. */
    fun selectPreset(id: String) {
        _state.update { it.copy(presetId = id) }
        invalidateMeasurement()
        val nextUrl = if (id == RecommendationSettingsUiState.CUSTOM_PRESET_ID) {
            _state.value.customUrl.trim().takeIf(RecommendationSettingsUiState::validUrl)
        } else {
            SpeedTestPresets.all.firstOrNull { it.id == id }?.url
        }
        if (nextUrl != null) recordSave(service.saveSpeedTestUrl(nextUrl))
    }

    /** Updates the custom URL draft and saves it when valid. */
    fun updateCustomUrl(text: String) {
        _state.update { it.copy(customUrl = text) }
        invalidateMeasurement()
        if (RecommendationSettingsUiState.validUrl(text)) {
            recordSave(service.saveSpeedTestUrl(text.trim()))
        }
    }

    /** Drops the current measurement and stops its download; a late result is ignored. */
    fun invalidateMeasurement() {
        measureJob?.cancel()
        measureJob = null
        measureGeneration++
        _state.update { it.copy(measuring = false, measured = null, limitApplied = false) }
    }

    /** Runs a speed measurement against the active URL. */
    fun measure() {
        val generation = ++measureGeneration
        val url = _state.value.activeUrl
        measureJob?.cancel()
        measureJob = scope.launch {
            _state.update { it.copy(measuring = true, measured = null, limitApplied = false) }
            recordSave(service.saveSpeedTestUrl(url))
            val result = service.measure(url)
            if (generation == measureGeneration) {
                _state.update { it.copy(measured = result, measuring = false) }
                measureJob = null
            }
        }
    }

    /** Applies the measured limit to the download speed budget. */
    fun applyProposedLimit() {
        val limit = _state.value.proposedLimit ?: return
        _state.update { it.copy(speedText = limit.toString(), limitApplied = true) }
        recordSave(service.saveDownloadSpeedMbps(limit))
    }

    /** Saves the preferred quality. */
    fun updatePreferredQuality(next: VideoQuality?) {
        _state.update { it.copy(preferredQuality = next) }
        recordSave(service.savePreferredQuality(next))
    }

    private fun recordSave(result: Result<Unit>) {
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }
}
