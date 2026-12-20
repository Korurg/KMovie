package com.github.korurg.feature.recommendation.domain

import com.github.korurg.shared.video.VideoQuality

/** Current recommendation settings read from the configuration. */
data class RecommendationSettingsSnapshot(
    /** Download speed budget, in megabits per second. */
    val downloadSpeedMbps: Int,
    /** URL used for a speed measurement. */
    val speedTestUrl: String,
    /** Preferred quality; `null` means any quality. */
    val preferredQuality: VideoQuality?,
)
