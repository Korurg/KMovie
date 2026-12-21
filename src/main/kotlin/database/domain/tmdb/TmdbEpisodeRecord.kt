package com.github.korurg.database.domain.tmdb

/** A TMDB episode as the database layer exposes it. */
data class TmdbEpisodeRecord(
    /** Season number. */
    val seasonNumber: Int,
    /** Episode number. */
    val episodeNumber: Int,
    /** TMDB episode identifier. */
    val tmdbEpisodeId: Long?,
    /** Localized name, or `null` when no translation is stored. */
    val name: String?,
    /** Localized overview. */
    val overview: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** TMDB still path. */
    val stillPath: String?,
    /** Whether the text comes from the requested language rather than the fallback. */
    val translated: Boolean,
    /** Last save time of the episode row. */
    val updatedAt: Long,
)
