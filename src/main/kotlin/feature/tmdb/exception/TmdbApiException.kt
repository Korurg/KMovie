package com.github.korurg.feature.tmdb.exception

/** TMDB answered with an error status for an otherwise well-formed request. */
class TmdbApiException(val statusCode: Int, val tmdbMessage: String? = null) :
    RuntimeException("TMDB answered $statusCode${tmdbMessage?.let { ": $it" } ?: ""}")
