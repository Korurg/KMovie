package com.github.korurg.feature.search.ui

import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality

/**
 * A search run's inputs as one value.
 *
 * A joined string let a query containing the separator collide with another set of
 * filters; a data class compares the fields themselves.
 */
data class RunKey(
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
    val sort: SortOption,
    /** Whether descending. */
    val descending: Boolean,
    /** Generation. */
    val generation: Int,
    /** Ranking revision. */
    val rankingRevision: Int = 0,
)
