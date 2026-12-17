package com.github.korurg.feature.tmdb.exception

/** TMDB answered 401: the key is missing, wrong or revoked. */
class TmdbAuthException(cause: Throwable? = null) : RuntimeException("TMDB rejected the API key", cause)
