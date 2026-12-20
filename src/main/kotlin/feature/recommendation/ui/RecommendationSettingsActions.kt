package com.github.korurg.feature.recommendation.ui

import com.github.korurg.shared.video.VideoQuality

/** User actions of the recommendation settings screen. */
interface RecommendationSettingsActions {
    /** Updates the download speed text. */
    fun onSpeedTextChanged(text: String)

    /** Selects a speed test preset. */
    fun onPresetSelected(id: String)

    /** Updates the custom speed test URL. */
    fun onCustomUrlChanged(text: String)

    /** Starts a measurement. */
    fun onMeasure()

    /** Applies the measured limit. */
    fun onApplyProposedLimit()

    /** Selects the preferred quality. */
    fun onPreferredQualitySelected(quality: VideoQuality?)
}
