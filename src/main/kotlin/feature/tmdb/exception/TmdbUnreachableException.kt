package com.github.korurg.feature.tmdb.exception

/** TMDB could not be reached at all: DNS, timeout, TLS, a blocked or broken network. */
class TmdbUnreachableException(detail: String? = null, cause: Throwable? = null) :
    RuntimeException("TMDB is unreachable${detail?.let { ": $it" }.orEmpty()}", cause)
