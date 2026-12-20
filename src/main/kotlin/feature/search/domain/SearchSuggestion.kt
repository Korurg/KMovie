package com.github.korurg.feature.search.domain

import com.github.korurg.shared.media.MediaType

/** One TMDB title suggestion in the search feature's own model. */
data class SearchSuggestion(
    /** TMDB identifier. */
    val id: Int,
    /** Media type. */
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
    val key: String get() = "${type.apiValue}:$id"
}
