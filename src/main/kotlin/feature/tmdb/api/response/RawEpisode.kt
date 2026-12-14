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
    val id: Long = 0,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("episode_number") val episodeNumber: Int = 0,
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null,
    @SerialName("still_path") val stillPath: String? = null,
)
