package com.github.korurg.feature.search.domain

/** Toggles descending when the selected sort is already active, otherwise picks its default direction. */
fun SearchFilterSelection.withSort(option: SearchSortOption): SearchFilterSelection = if (sort == option) {
    copy(descending = !descending)
} else {
    copy(sort = option, descending = option.defaultDescending)
}
