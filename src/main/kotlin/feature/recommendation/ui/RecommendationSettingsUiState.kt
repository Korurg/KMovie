package com.github.korurg.feature.recommendation.ui

import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.speed.MAX_DOWNLOAD_SPEED_MBPS
import com.github.korurg.shared.speed.MIN_DOWNLOAD_SPEED_MBPS
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.SpeedTestPresets
import com.github.korurg.shared.speed.speedLimitFromMeasurement
import com.github.korurg.shared.video.VideoQuality

/** Immutable state of the recommendation settings screen. */
data class RecommendationSettingsUiState(
    /** Text of the download speed budget field. */
    val speedText: String = "",
    /** Selected speed test preset, or [CUSTOM_PRESET_ID] for a custom URL. */
    val presetId: String = CUSTOM_PRESET_ID,
    /** Custom speed test URL. */
    val customUrl: String = "",
    /** Whether a measurement is running. */
    val measuring: Boolean = false,
    /** Result of the last measurement. */
    val measured: SpeedResult? = null,
    /** Whether the proposed limit was applied to the budget. */
    val limitApplied: Boolean = false,
    /** Preferred quality; `null` means any quality. */
    val preferredQuality: VideoQuality? = null,
    /** User-visible error of the last save, if any. */
    val messageKey: MessageKey? = null,
) {
    /** URL that the current preset or custom field points to. */
    val activeUrl: String
        get() = if (presetId == CUSTOM_PRESET_ID) {
            customUrl.trim()
        } else {
            SpeedTestPresets.all.firstOrNull { it.id == presetId }?.url.orEmpty()
        }

    /** Whether [activeUrl] is an HTTP(S) URL. */
    val urlValid: Boolean get() = validUrl(activeUrl)

    /** Whether [speedText] is an integer inside the configurable range. */
    val speedValid: Boolean
        get() = speedText.toIntOrNull()?.let { it in MIN_DOWNLOAD_SPEED_MBPS..MAX_DOWNLOAD_SPEED_MBPS } == true

    /** Limit proposed by the last successful measurement. */
    val proposedLimit: Int? get() = measured?.let(::speedLimitFromMeasurement)

    companion object {
        /** Preset identifier of the editable custom URL. */
        const val CUSTOM_PRESET_ID = "custom"

        /** Whether [text] looks like an HTTP(S) URL. */
        fun validUrl(text: String): Boolean {
            val trimmed = text.trim()
            return trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
        }
    }
}
