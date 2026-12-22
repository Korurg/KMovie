package com.github.korurg.database.domain.application

/** TMDB identity and series facts of a stored title, for collection queries. */
data class TitleTmdbInfoRecord(
    /** Title identifier. */
    val titleId: Long,
    /** Linked TMDB identifier. */
    val tmdbId: Long,
    /** TMDB production status, such as `Returning Series` or `Ended`. */
    val status: String?,
    /** Number of episodes reported by TMDB, when known. */
    val numberOfEpisodes: Int?,
)
