package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.shared.error.JackettAllUnavailableException
import com.github.korurg.shared.error.JackettNotConfiguredException
import com.github.korurg.shared.error.TmdbUnreachableException

/** Translates a Jackett search failure into the search domain failure. */
fun Throwable.toJackettSearchFailure(): SearchFailure = when (this) {
    is JackettNotConfiguredException -> SearchFailure.NOT_CONFIGURED
    is JackettAllUnavailableException -> SearchFailure.UNAVAILABLE
    else -> SearchFailure.FAILED
}

/** Translates a TMDB suggestion failure into the search domain failure. */
fun Throwable.toTmdbSearchFailure(): SearchFailure = when (this) {
    is TmdbUnreachableException -> SearchFailure.UNREACHABLE
    else -> SearchFailure.FAILED
}
