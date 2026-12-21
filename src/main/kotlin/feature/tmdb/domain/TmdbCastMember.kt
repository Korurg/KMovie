package com.github.korurg.feature.tmdb.domain

/** One actor of the cast, with the role if TMDB knows it. */
data class TmdbCastMember(
    /** Name. */
    val name: String,
    /** Character. */
    val character: String?,
    /** TMDB person identifier, when the response carried it. */
    val id: Long? = null,
    /** TMDB profile path. */
    val profilePath: String? = null,
)
