package com.github.korurg.feature.jackett.domain

/** Sort order of a Jackett search; [defaultDescending] is what the UI starts with. */
enum class SortOption(val defaultDescending: Boolean) {
    /** Recommended. */
    RECOMMENDED(true),

    /** Peers. */
    PEERS(true),

    /** Size. */
    SIZE(true),

    /** Quality. */
    QUALITY(true),
}
