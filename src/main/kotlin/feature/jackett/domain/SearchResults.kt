package com.github.korurg.feature.jackett.domain

data class SearchResults(val items: List<SearchResult>, val failedIndexers: List<String>)
