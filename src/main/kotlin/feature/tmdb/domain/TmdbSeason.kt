package com.github.korurg.feature.tmdb.domain

/** One season of a series, as the details screen lists it. */
data class TmdbSeason(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val airYear: Int?,
    val posterPath: String?,
)
