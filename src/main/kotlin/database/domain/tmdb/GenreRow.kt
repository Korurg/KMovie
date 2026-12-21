package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.media.MediaType

/** One genre as it is written to the catalog: TMDB's id, its name and the media type. */
data class GenreRow(
    /** Genre ID. */
    val genreId: Int,
    /** Name. */
    val name: String,
    /** Media. */
    val media: MediaType,
)
