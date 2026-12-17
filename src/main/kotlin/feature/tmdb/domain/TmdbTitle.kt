package com.github.korurg.feature.tmdb.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import kotlinx.serialization.Serializable

/** One title from a search or a curated list. */
@Serializable
data class TmdbTitle(
    /** Identifier. */
    val id: TmdbId,
    /** Type. */
    val type: MediaType,
    /** Title. */
    val title: String,
    /** Original title. */
    val originalTitle: String?,
    /** Overview text. */
    val overview: String,
    /** TMDB poster path. */
    val posterPath: String?,
    /** TMDB backdrop path. */
    val backdropPath: String?,
    /** Release year. */
    val releaseYear: Int?,
    /** Average vote. */
    val voteAverage: Double,
    /** Number of votes. */
    val voteCount: Int,
    /** Genre ids. */
    val genreIds: List<Int>,
) {
    /** Stable identity across movie and series namespaces. */
    val key: String get() = "${type.apiValue}:${id.value}"
}
