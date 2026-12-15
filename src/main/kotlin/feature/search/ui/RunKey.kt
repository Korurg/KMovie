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
    val query: String,
    val category: String?,
    val voice: String?,
    val quality: VideoQuality?,
    val season: Int?,
    val sort: SortOption,
    val descending: Boolean,
    val generation: Int,
    val rankingRevision: Int = 0,
)
