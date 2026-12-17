package com.github.korurg.feature.tmdb.exception

/** TMDB answered with an error status for an otherwise well-formed request. */
class TmdbApiException(
    /** Status code. */
    val statusCode: Int,
    /** TMDB message. */
    val tmdbMessage: String? = null,
    cause: Throwable? = null,
) : RuntimeException("TMDB answered $statusCode${tmdbMessage?.let { ": $it" }.orEmpty()}", cause)
