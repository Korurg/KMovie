package com.github.korurg.feature.tmdb.domain

/** One actor of the cast, with the role if TMDB knows it. */
data class TmdbCastMember(
    val name: String,
    val character: String?,
)
