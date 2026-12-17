package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One episode of a season: `/tv/{id}/season/{n}`.
 *
 * The list endpoint is the only place TMDB gives episode names; the title's own
 * `seasons` array carries the count but not the episodes themselves.
 */
@Serializable
data class RawEpisode(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String? = null,
    /** Overview text. */
    val overview: String? = null,
    /** Episode number. */
    @SerialName("episode_number") val episodeNumber: Int = 0,
    /** Season number. */
    @SerialName("season_number") val seasonNumber: Int = 0,
    /** Air date. */
    @SerialName("air_date") val airDate: String? = null,
    /** Runtime. */
    val runtime: Int? = null,
    /** Still path. */
    @SerialName("still_path") val stillPath: String? = null,
)
