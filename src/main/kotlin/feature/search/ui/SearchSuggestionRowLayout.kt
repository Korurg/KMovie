package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.domain.SearchSuggestion

/** Which suggestion cards fit into one collapsed row and whether it needs a "Show all" tile. */
internal data class SearchSuggestionRowLayout(
    /** Suggestions visible in the collapsed row. */
    val visible: List<SearchSuggestion>,
    /** Whether the last slot shows the "Show all" tile instead of a card. */
    val showAll: Boolean,
)

/** Lays out one collapsed row: when results overflow, the last slot becomes the show-all tile. */
internal fun searchSuggestionRowLayout(suggestions: List<SearchSuggestion>, slots: Int): SearchSuggestionRowLayout {
    val capacity = slots.coerceAtLeast(1)
    val hasOverflow = suggestions.size > capacity
    val visible = if (hasOverflow) suggestions.take((capacity - 1).coerceAtLeast(1)) else suggestions
    return SearchSuggestionRowLayout(
        visible = visible,
        showAll = hasOverflow && capacity > 1,
    )
}
