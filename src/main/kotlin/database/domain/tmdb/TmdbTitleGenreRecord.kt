package com.github.korurg.database.domain.tmdb

/** One genre of a TMDB title, with the localized name when the catalog knows it. */
data class TmdbTitleGenreRecord(
    /** TMDB genre identifier. */
    val genreId: Int,
    /** Name in the requested language or its fallback; `null` when no name is stored. */
    val name: String?,
)
