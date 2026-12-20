package com.github.korurg.feature.title.domain

import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize

/** One release search request of the title card. */
data class TitleSearchQuery(
    /** Text handed to Jackett. */
    val query: String,
    /** Stored title the search is for. */
    val storedTitleId: Long?,
    /** Season the current episode target belongs to. */
    val targetSeason: Int?,
    /** Category filter. */
    val category: String?,
    /** Voice filter. */
    val voice: String?,
    /** Quality filter. */
    val quality: VideoQuality?,
    /** Season filter. */
    val season: Int?,
    /** Sort. */
    val sort: TitleSort,
    /** Whether descending. */
    val descending: Boolean,
    /** Search cache generation; incremented by refresh. */
    val generation: Int,
    /** Monitor size for the ranking profile. */
    val monitorSize: MonitorSize?,
)
