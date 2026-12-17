package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.Serializable

/** Body of `genre/{type}/list`. */
@Serializable
data class RawGenreList(
    /** Genres. */
    val genres: List<RawGenre> = emptyList(),
)
