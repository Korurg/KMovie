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
    /** Category. */
    val category: String? = null,
    /** Voice. */
    val voice: String? = null,
    /** Quality. */
    val quality: VideoQuality? = null,
    /** Season. */
    val season: Int? = null,
    /** Sort. */
    val sort: SortOption = SortOption.RECOMMENDED,
    /** Whether descending. */
    val descending: Boolean = SortOption.RECOMMENDED.defaultDescending,
)
