package com.github.korurg.feature.title.domain

/** What failed while searching releases for the title card. */
enum class TitleSearchError {
    /** Jackett is not configured. */
    CONFIGURE_JACKETT,

    /** No Jackett connection is available. */
    JACKETT_UNAVAILABLE,

    /** Any other search failure. */
    FAILED,
}
