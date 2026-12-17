package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Paging envelope of TMDB v3 lists.
 *
 * The wire format of the API lives in this package: only the fields the app shows
 * are declared, the shared [kotlinx.serialization.json.Json] ignores the rest.
 * Movie and series shapes overlap heavily, so a single DTO covers both and the
 * `title`/`name`, `release_date`/`first_air_date` pairs are resolved by accessors
 * instead of two duplicated hierarchies.
 *
 * @see <a href="https://developer.themoviedb.org/reference/getting-started">TMDB API reference</a>
 */
@Serializable
data class PagedResponse<T>(
    /** Page number. */
    val page: Int = 0,
    /** Results on this page. */
    val results: List<T> = emptyList(),
    /** Total pages. */
    @SerialName("total_pages") val totalPages: Int = 0,
    /** Total results. */
    @SerialName("total_results") val totalResults: Int = 0,
)
