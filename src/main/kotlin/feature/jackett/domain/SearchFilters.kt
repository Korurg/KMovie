package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.video.VideoQuality

/** What the user narrowed a search down to. */
data class SearchFilters(
    /** Category. */
    val category: String? = null,
    /** Voice. */
    val voice: String? = null,
    /** Quality. */
    val quality: VideoQuality? = null,
    /** Season. */
    val season: Int? = null,
)
