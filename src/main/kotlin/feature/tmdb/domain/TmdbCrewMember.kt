package com.github.korurg.feature.tmdb.domain

/** One crew member of a title. */
data class TmdbCrewMember(
    /** TMDB person identifier. */
    val personId: Long,
    /** Name. */
    val name: String,
    /** Job. */
    val job: String,
    /** Department. */
    val department: String,
)
