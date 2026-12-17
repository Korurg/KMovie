package com.github.korurg.feature.tmdb

import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails

/**
 * What a title is called when searching Jackett for it.
 *
 * The name follows the UI language: with Russian selected, the Russian title is what
 * the trackers' release lists are named after, so that is what finds torrents. TMDB
 * already returns the localized name for the requested language, so it is used as-is;
 * the year narrows the match when several films share a name and is dropped when TMDB
 * has no date.
 */
data class ReleaseQuery(
    /** Query. */
    val query: String,
    /** Year. */
    val year: Int?,
) {
    /** Text. */
    val text: String get() = listOfNotNull(query, year?.toString()).joinToString(" ")
}

/** Jackett query for [details]: the localized title, plus the year. */
fun releaseQueryFor(details: TmdbTitleDetails): ReleaseQuery = ReleaseQuery(details.title, details.releaseYear)
