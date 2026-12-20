package com.github.korurg.feature.search.domain

/** One value of a filter row, with whether the current results can use it. */
data class SearchFilterOption<T>(
    /** Value. */
    val value: T,
    /** Whether available. */
    val available: Boolean,
)
