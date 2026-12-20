package com.github.korurg.feature.search.domain

/** Translates integration failures into search domain failures. */
interface SearchFailureClassifier {
    /** Classifies a Jackett search failure. */
    fun jackett(error: Throwable): SearchFailure

    /** Classifies a TMDB suggestion failure. */
    fun tmdb(error: Throwable): SearchFailure
}
