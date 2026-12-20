package com.github.korurg.feature.search.domain

import com.github.korurg.shared.video.VideoQuality

/** Inputs of one search run; any change means the cached results are stale. */
data class SearchRunKey(
    /** Query. */
    val query: String,
    /** Category. */
    val category: String?,
    /** Voice. */
    val voice: String?,
    /** Quality. */
    val quality: VideoQuality?,
    /** Season. */
    val season: Int?,
    /** Sort. */
    val sort: SearchSortOption,
    /** Whether descending. */
    val descending: Boolean,
    /** Generation incremented by refresh. */
    val generation: Int,
    /** Revision bumped after a studio rating changes. */
    val rankingRevision: Int = 0,
)
