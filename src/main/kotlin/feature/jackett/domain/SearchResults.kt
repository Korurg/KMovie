package com.github.korurg.feature.jackett.domain

data class SearchResults(
    /** Items. */
    val items: List<SearchResult>,
    /** Failed indexers. */
    val failedIndexers: List<String>,
)
