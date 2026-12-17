package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One season of a series' `seasons` array. */
@Serializable
data class RawSeason(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String = "",
    /** Overview text. */
    val overview: String = "",
    /** Season number. */
    @SerialName("season_number") val seasonNumber: Int = 0,
    /** Episode count. */
    @SerialName("episode_count") val episodeCount: Int = 0,
    /** Air date. */
    @SerialName("air_date") val airDate: String? = null,
    /** TMDB poster path. */
    @SerialName("poster_path") val posterPath: String? = null,
)
