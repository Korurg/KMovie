package com.github.korurg.feature.recommendation.domain

import com.github.korurg.shared.video.VideoQuality

/**
 * How the release's bitrate fits the configured download budget and the quality target.
 *
 * The target is the preferred quality when one is configured; otherwise it is the
 * monitor height. [exceedsTarget] and [matchesTarget] describe that chosen comparison.
 */
data class SpeedAssessment(
    /** Grade. */
    val grade: ReleaseGrade,
    /** Required mbps. */
    val requiredMbps: Double?,
    /** Limit mbps. */
    val limitMbps: Int,
    /** Quality. */
    val quality: VideoQuality,
    val exceedsTarget: Boolean,
    val matchesTarget: Boolean,
    /** Preferred quality. */
    val preferredQuality: VideoQuality? = null,
    /** Whether below preferred. */
    val belowPreferred: Boolean = false,
)
