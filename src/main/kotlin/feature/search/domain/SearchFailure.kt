package com.github.korurg.feature.search.domain

/** Why a search or suggestion request failed, independent of integration exceptions. */
enum class SearchFailure {
    /** Jackett is not configured. */
    NOT_CONFIGURED,

    /** No Jackett connection could serve the request. */
    UNAVAILABLE,

    /** TMDB is not reachable. */
    UNREACHABLE,

    /** Unexpected failure. */
    FAILED,
}
