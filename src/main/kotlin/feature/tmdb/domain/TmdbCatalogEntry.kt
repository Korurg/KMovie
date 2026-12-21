package com.github.korurg.feature.tmdb.domain

/**
 * Stored TMDB title together with the moment full details were last fetched.
 *
 * [detailsFetchedAt] is `null` for a summary saved from a popular list or search
 * result: the row has a name, poster and overview, but not runtime, credits or
 * seasons yet.
 */
data class TmdbCatalogEntry(
    /** Stored title details. */
    val details: TmdbTitleDetails,
    /** Time full details were last fetched in epoch milliseconds, or `null` for a summary. */
    val detailsFetchedAt: Long?,
)
