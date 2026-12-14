package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Full detail of one season: `/tv/{id}/season/{n}`. */
@Serializable
data class RawSeasonDetails(
    val id: Long = 0,
    val name: String = "",
    val overview: String? = null,
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("air_date") val airDate: String? = null,
    val episodes: List<RawEpisode> = emptyList(),
)
