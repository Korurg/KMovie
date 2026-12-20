package com.github.korurg.feature.home.domain

import com.github.korurg.shared.media.MediaType

/**
 * One card of a home popular rail.
 *
 * The home UI renders only these fields; the shell maps the card to a title-card
 * navigation target, so the home feature never depends on the title feature.
 */
data class HomePopularTitle(
    /** TMDB identifier. */
    val id: Int,
    /** Media type. */
    val type: MediaType,
    /** Localized title. */
    val title: String,
    /** Original title. */
    val originalTitle: String?,
    /** Release year. */
    val releaseYear: Int?,
    /** TMDB poster path. */
    val posterPath: String?,
    /** Average vote. */
    val voteAverage: Double,
)
