package com.github.korurg.database.domain.tmdb

/** One cast member of a TMDB title, in TMDB billing order. */
data class TmdbCastRecord(
    /** TMDB person identifier. */
    val personId: Long,
    /** Name. */
    val name: String,
    /** TMDB profile path. */
    val profilePath: String?,
    /** Character played, when known. */
    val character: String?,
)
