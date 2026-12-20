package com.github.korurg.feature.title.domain

/** What failed while loading the title card. */
enum class TitleLoadError {
    /** TMDB could not be reached. */
    TMDB_UNREACHABLE,

    /** The details request failed. */
    TMDB_DETAILS_FAILED,
}
