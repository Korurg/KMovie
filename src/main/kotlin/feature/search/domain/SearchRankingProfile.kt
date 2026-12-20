package com.github.korurg.feature.search.domain

import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize

/** Inputs the ranking needs, built from settings, audio ratings and the monitor. */
data class SearchRankingProfile(
    /** Download speed budget, in megabits per second. */
    val downloadSpeedMbps: Int,
    /** Studios. */
    val studios: List<SearchStudioPriority> = emptyList(),
    /** Preferred studio ID. */
    val preferredStudioId: Long? = null,
    /** Monitor size. */
    val monitorSize: MonitorSize? = null,
    /** Target season. */
    val targetSeason: Int? = null,
    /** `null` means any quality and falls back to matching against [monitorSize]. */
    val preferredQuality: VideoQuality? = null,
)
