package com.github.korurg.feature.tmdb.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import kotlinx.serialization.Serializable

/** One title from a search or a curated list. */
@Serializable
data class TmdbTitle(
    val id: TmdbId,
    val type: MediaType,
    val title: String,
    val originalTitle: String?,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseYear: Int?,
    val voteAverage: Double,
    val voteCount: Int,
    val genreIds: List<Int>,
) {
    /** Stable identity across movie and series namespaces. */
    val key: String get() = "${type.apiValue}:${id.value}"
}
