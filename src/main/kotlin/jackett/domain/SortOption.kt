package com.github.korurg.jackett.domain

/** Sort order of a Jackett search; [defaultDescending] is what the UI starts with. */
enum class SortOption(val defaultDescending: Boolean) {
    PEERS(true), SIZE(true), QUALITY(true)
}
