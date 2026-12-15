package com.github.korurg.feature.jackett.domain

/** Sort order of a Jackett search; [defaultDescending] is what the UI starts with. */
enum class SortOption(val defaultDescending: Boolean) {
    RECOMMENDED(true),
    PEERS(true),
    SIZE(true),
    QUALITY(true),
}
