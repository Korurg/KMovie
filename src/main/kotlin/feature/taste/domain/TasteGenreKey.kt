package com.github.korurg.feature.taste.domain

import com.github.korurg.shared.media.MediaType

/** One genre a statement is limited to: [mediaType] plus its TMDB genre id. */
data class TasteGenreKey(
    /** Media type. */
    val mediaType: MediaType,
    /** TMDB genre identifier. */
    val tmdbGenreId: Int,
)
