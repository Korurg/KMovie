package com.github.korurg.feature.jackett.domain

/** One value of a filter row, with whether the current results can use it. */
data class FilterOption<T>(val value: T, val available: Boolean)
