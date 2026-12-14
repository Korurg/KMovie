package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.Serializable

/** One genre of `genre/{type}/list` or of a title's `genres` array. */
@Serializable
data class RawGenre(
    val id: Int = 0,
    val name: String = "",
)
