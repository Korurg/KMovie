package com.github.korurg.feature.search.domain

import com.github.korurg.shared.video.VideoQuality

/** How the release's bitrate fits the configured budget and quality target. */
data class SearchSpeedAssessment(
    /** Grade. */
    val grade: SearchReleaseGrade,
    /** Required mbps. */
    val requiredMbps: Double?,
    /** Limit mbps. */
    val limitMbps: Int,
    /** Quality. */
    val quality: VideoQuality,
    /** Whether the quality is above the target. */
    val exceedsTarget: Boolean,
    /** Whether the quality matches the target. */
    val matchesTarget: Boolean,
    /** Preferred quality. */
    val preferredQuality: VideoQuality? = null,
    /** Whether the quality is below the preferred one. */
    val belowPreferred: Boolean = false,
)
