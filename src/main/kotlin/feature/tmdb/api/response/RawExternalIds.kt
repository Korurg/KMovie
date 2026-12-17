package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `external_ids` of a title: the ids other services know it by. */
@Serializable
data class RawExternalIds(
    /** IMDb ID. */
    @SerialName("imdb_id") val imdbId: String? = null,
    /** TVDB ID. */
    @SerialName("tvdb_id") val tvdbId: Long? = null,
)
