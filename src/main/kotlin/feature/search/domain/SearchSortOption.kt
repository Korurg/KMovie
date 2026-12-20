package com.github.korurg.feature.search.domain

/** Sort order of a search; [defaultDescending] is what the UI starts with. */
enum class SearchSortOption(val defaultDescending: Boolean) {
    /** Recommended. */
    RECOMMENDED(true),

    /** Peers. */
    PEERS(true),

    /** Size. */
    SIZE(true),

    /** Quality. */
    QUALITY(true),
}
