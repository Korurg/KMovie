package com.github.korurg.database.domain

import com.github.korurg.shared.media.MediaType

/** One genre as it is written to the catalog: TMDB's id, its name and the media type. */
data class GenreRow(val genreId: Int, val name: String, val media: MediaType)
