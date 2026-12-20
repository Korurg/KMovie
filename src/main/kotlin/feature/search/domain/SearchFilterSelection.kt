package com.github.korurg.feature.search.domain

import com.github.korurg.shared.video.VideoQuality

/** Values of every search filter, sent as one change from the screen. */
data class SearchFilterSelection(
    /** Category value or `null` for all. */
    val category: String?,
    /** Voice value or `null` for all. */
    val voice: String?,
    /** Quality or `null` for all. */
    val quality: VideoQuality?,
    /** Season or `null` for all. */
    val season: Int?,
    /** Sort option. */
    val sort: SearchSortOption,
    /** Descending order. */
    val descending: Boolean,
)
