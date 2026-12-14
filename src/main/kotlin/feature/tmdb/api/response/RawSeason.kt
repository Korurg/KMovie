package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One season of a series' `seasons` array. */
@Serializable
data class RawSeason(
    val id: Long = 0,
    val name: String = "",
    val overview: String = "",
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
)
