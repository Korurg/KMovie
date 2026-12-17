package com.github.korurg.feature.tmdb.api

/** Outcome of the cheapest TMDB call, used by the settings connection check. */
sealed interface TmdbProbe {
    /** TMDB answered and accepted the key. */
    data object Connected : TmdbProbe

    /** TMDB answered and rejected the key: the network works, the key does not. */
    data object Unauthorized : TmdbProbe

    /** TMDB did not answer at all. */
    data class Unreachable(
        /** Detail message. */
        val detail: String?,
    ) : TmdbProbe
}
