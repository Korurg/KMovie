package com.github.korurg.database.domain.tmdb

/** A TMDB season as the database layer exposes it. */
data class TmdbSeasonRecord(
    /** Identifier. */
    val id: Long,
    /** Season number. */
    val seasonNumber: Int,
    /** TMDB season identifier. */
    val tmdbSeasonId: Long?,
    /** Localized name, or `null` when no translation is stored. */
    val name: String?,
    /** Localized overview. */
    val overview: String?,
    /** Episode count. */
    val episodeCount: Int,
    /** Air date. */
    val airDate: String?,
    /** TMDB poster path. */
    val posterPath: String?,
)
