package com.github.korurg.feature.tmdb.domain

/**
 * Stored TMDB title details together with the moment they were last saved.
 */
data class TmdbCatalogEntry(
    /** Stored title details. */
    val details: TmdbTitleDetails,
    /** Time of the last save in epoch milliseconds. */
    val updatedAt: Long,
)
