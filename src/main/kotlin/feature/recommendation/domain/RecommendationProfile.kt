package com.github.korurg.feature.recommendation.domain

import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.shared.video.VideoQuality

/** Inputs the scorer needs; built once per search from settings, audio ratings and the monitor. */
data class RecommendationProfile(
    val downloadSpeedMbps: Int,
    val studios: List<StudioPriority> = emptyList(),
    val preferredStudioId: Long? = null,
    val monitorSize: MonitorSize? = null,
    val targetSeason: Int? = null,
    /** `null` means any quality and falls back to matching against [monitorSize]. */
    val preferredQuality: VideoQuality? = null,
)
