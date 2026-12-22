package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.release.SearchResult

private const val CATEGORY_GROUP_DIVISOR = 1000
private const val CATEGORY_MOVIE = 2
private const val CATEGORY_TV = 5
private const val CATEGORY_AUDIO = 3
private const val CATEGORY_BOOK = 7

/** TorrServer category from the first digit of the Torznab group. */
fun SearchResult.categoryKey(): String? = when (categories.firstOrNull()?.toIntOrNull()?.div(CATEGORY_GROUP_DIVISOR)) {
    CATEGORY_MOVIE -> "movie"
    CATEGORY_TV -> "tv"
    CATEGORY_AUDIO -> "audio"
    CATEGORY_BOOK -> "book"
    else -> null
}
