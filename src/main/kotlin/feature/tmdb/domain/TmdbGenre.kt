package com.github.korurg.feature.tmdb.domain

/** A genre as the app shows it; ids are TMDB's. */
data class TmdbGenre(
    val id: Int,
    val name: String,
)
