package com.github.korurg.feature.home.domain

/** Outcome of loading the home popular rails from TMDB. */
sealed interface HomePopularResult {
    /** Both rails loaded. */
    data class Loaded(
        /** Popular films. */
        val movies: List<HomePopularTitle>,
        /** Popular series. */
        val series: List<HomePopularTitle>,
    ) : HomePopularResult

    /** TMDB could not be reached at all; a transient failure worth retrying. */
    data object Unreachable : HomePopularResult

    /** TMDB is switched off or has no key, so the rails are not loaded. */
    data object Unavailable : HomePopularResult

    /** Any other failure: a rejected key, an API error or a load failure. */
    data object Failed : HomePopularResult
}
