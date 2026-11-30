package com.github.korurg.tmdb.domain

/** TMDB could not be reached at all: DNS, timeout, TLS, a blocked or broken network. */
class TmdbUnreachableException(detail: String? = null) :
    RuntimeException("TMDB is unreachable${detail?.let { ": $it" } ?: ""}")
