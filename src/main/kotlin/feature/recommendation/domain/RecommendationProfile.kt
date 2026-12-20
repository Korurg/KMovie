package com.github.korurg.feature.recommendation.domain

import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize

/** Inputs the scorer needs; built once per search from settings, audio ratings and the monitor. */
data class RecommendationProfile(
    /** Download speed mbps. */
    val downloadSpeedMbps: Int,
    /** Studios. */
    val studios: List<StudioPriority> = emptyList(),
    /** Preferred studio ID. */
    val preferredStudioId: Long? = null,
    /** Monitor size. */
    val monitorSize: MonitorSize? = null,
    /** Target season. */
    val targetSeason: Int? = null,
    /** `null` means any quality and falls back to matching against [monitorSize]. */
    val preferredQuality: VideoQuality? = null,
)
