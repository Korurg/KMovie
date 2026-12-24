package com.github.korurg.feature.title.ui

/** Why a series row without a file cannot be started right now. */
enum class EpisodePlayBlock {
    /** Releases are still being searched. */
    LOADING,

    /** The release search failed. */
    SEARCH_FAILED,

    /** The release season filter hides the episode's season. */
    SEASON_FILTERED,

    /** No release can hold this episode. */
    NO_RELEASE,

    /** The row is not a numbered episode. */
    NO_EPISODE,
}
