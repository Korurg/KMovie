package com.github.korurg.feature.title.domain

import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.media.MediaType

/**
 * Picks the candidate a search result list confidently identifies, or `null`.
 *
 * Pure on purpose: accepting "the first result" used to attach a remake or a film to a
 * series, and this is what a test pins.
 */
fun chooseTitleMatch(name: String, type: MediaType, year: Int?, results: List<TmdbTitle>): TmdbTitle? {
    if (results.isEmpty()) return null
    // A result of another type is never a confident match: a film and a series can
    // share a name and the card would mix the two.
    val sameType = results.filter { it.type == type }
    if (sameType.isEmpty()) return null
    val exactName = sameType.filter { it.title.equals(name, ignoreCase = true) }
    val pool = exactName.ifEmpty { sameType }
    if (year != null) {
        return pool.firstOrNull { it.releaseYear == year }
    }
    // No year to disambiguate: only an unambiguous answer counts.
    return pool.singleOrNull()
}
