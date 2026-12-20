package com.github.korurg.feature.title.domain

import com.github.korurg.shared.video.VideoQuality

/** One release of the title card as the UI sees it. */
data class TitleRelease(
    /** Stable key. */
    val key: String,
    /** Title. */
    val title: String?,
    /** Size. */
    val size: Long?,
    /** Quality. */
    val quality: VideoQuality,
    /** Tracker. */
    val tracker: String?,
    /** Seeders. */
    val seeders: Long?,
    /** Seasons the release covers. */
    val seasons: List<Int>,
    /** Link handed to TorrServer, when the release has one. */
    val torrentLink: String?,
)
