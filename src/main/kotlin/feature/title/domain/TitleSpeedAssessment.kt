package com.github.korurg.feature.title.domain

import com.github.korurg.shared.video.VideoQuality

/** How the release's bitrate fits the download budget and the quality target. */
data class TitleSpeedAssessment(
    /** Grade. */
    val grade: TitleReleaseGrade,
    /** Required mbps. */
    val requiredMbps: Double?,
    /** Limit mbps. */
    val limitMbps: Int,
    /** Quality. */
    val quality: VideoQuality,
    /** Whether the bitrate exceeds the target. */
    val exceedsTarget: Boolean,
    /** Whether the bitrate matches the target. */
    val matchesTarget: Boolean,
    /** Preferred quality. */
    val preferredQuality: VideoQuality? = null,
    /** Whether below preferred. */
    val belowPreferred: Boolean = false,
)
