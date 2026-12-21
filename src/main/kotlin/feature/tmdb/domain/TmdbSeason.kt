package com.github.korurg.feature.tmdb.domain

/** One season of a series, as the details screen lists it. */
data class TmdbSeason(
    /** Season number. */
    val seasonNumber: Int,
    /** Name. */
    val name: String,
    /** Episode count. */
    val episodeCount: Int,
    /** Air year. */
    val airYear: Int?,
    /** TMDB poster path. */
    val posterPath: String?,
    /** TMDB season identifier. */
    val tmdbSeasonId: Long? = null,
    /** Full air date. */
    val airDate: String? = null,
    /** Overview text. */
    val overview: String? = null,
)
