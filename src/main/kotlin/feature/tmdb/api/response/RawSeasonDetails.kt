package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Full detail of one season: `/tv/{id}/season/{n}`. */
@Serializable
data class RawSeasonDetails(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String = "",
    /** Overview text. */
    val overview: String? = null,
    /** Season number. */
    @SerialName("season_number") val seasonNumber: Int = 0,
    /** Air date. */
    @SerialName("air_date") val airDate: String? = null,
    /** Episodes. */
    val episodes: List<RawEpisode> = emptyList(),
)
