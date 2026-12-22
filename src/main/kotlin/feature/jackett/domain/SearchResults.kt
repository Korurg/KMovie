package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.release.SearchResult

data class SearchResults(
    /** Items. */
    val items: List<SearchResult>,
    /** Failed indexers. */
    val failedIndexers: List<String>,
)
