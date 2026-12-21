package com.github.korurg.database.domain.tmdb

/** One crew member of a TMDB title. */
data class TmdbCrewRecord(
    /** TMDB person identifier. */
    val personId: Long,
    /** Name. */
    val name: String,
    /** Job. */
    val job: String,
    /** Department. */
    val department: String,
)
