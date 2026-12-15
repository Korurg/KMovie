package com.github.korurg.feature.title.ui

import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality

/**
 * Filters of the release list as one value.
 *
 * They travel together everywhere (screen state → list → chips → search), and as
 * separate parameters they made the composable unreadable and easy to mix up.
 */
data class ReleaseFilters(
    val category: String? = null,
    val voice: String? = null,
    val quality: VideoQuality? = null,
    val season: Int? = null,
    val sort: SortOption = SortOption.RECOMMENDED,
    val descending: Boolean = SortOption.RECOMMENDED.defaultDescending,
)
