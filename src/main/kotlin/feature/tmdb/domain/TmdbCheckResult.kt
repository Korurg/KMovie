package com.github.korurg.feature.tmdb.domain

/** Result of the settings connection check and the genre reload that follows a success. */
data class TmdbCheckResult(
    /** Connection status. */
    val status: TmdbStatus,
    /** Whether the genre catalog is loaded completely after an accepted key. */
    val genresLoaded: Boolean,
)
