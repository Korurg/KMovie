package com.github.korurg.feature.title.domain

/** One value of a release filter row, with whether the current results can use it. */
data class TitleFilterOption<T>(
    /** Value. */
    val value: T,
    /** Whether available. */
    val available: Boolean,
)
