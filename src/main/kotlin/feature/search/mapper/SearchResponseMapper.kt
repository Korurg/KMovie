package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.search.domain.SearchFilters
import com.github.korurg.feature.search.domain.SearchResponse
import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.jackett.domain.SearchFilters as JackettSearchFilters
import com.github.korurg.feature.jackett.domain.SearchResponse as JackettSearchResponse
import com.github.korurg.feature.jackett.domain.SortOption as JackettSortOption

/** Maps a Jackett response into the search feature model. */
fun JackettSearchResponse.toSearchResponse(): SearchResponse = SearchResponse(
    items = items.map { it.toSearchRelease() },
    categories = categories.map { SearchFilterOptionMapper.map(it) },
    voices = voices.map { SearchFilterOptionMapper.map(it) },
    qualities = qualities.map { SearchFilterOptionMapper.map(it) },
    seasons = seasons.map { SearchFilterOptionMapper.map(it) },
    failedIndexers = failedIndexers,
    totalResults = totalResults,
)

/** Maps own filters to Jackett search filters. */
fun SearchFilters.toJackettFilters(): JackettSearchFilters = JackettSearchFilters(
    category = category,
    voice = voice,
    quality = quality,
    season = season,
)

/** Maps the own sort option to Jackett's. */
fun SearchSortOption.toJackettSort(): JackettSortOption = when (this) {
    SearchSortOption.RECOMMENDED -> JackettSortOption.RECOMMENDED
    SearchSortOption.PEERS -> JackettSortOption.PEERS
    SearchSortOption.SIZE -> JackettSortOption.SIZE
    SearchSortOption.QUALITY -> JackettSortOption.QUALITY
}
