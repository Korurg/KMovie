package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.video.VideoQuality

/** What the user narrowed a search down to. */
data class SearchFilters(
    val category: String? = null,
    val voice: String? = null,
    val quality: VideoQuality? = null,
    val season: Int? = null,
)
