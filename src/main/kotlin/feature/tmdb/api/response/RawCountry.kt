package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of a title's `production_countries`. */
@Serializable
data class RawCountry(
    @SerialName("iso_3166_1") val iso: String = "",
    val name: String = "",
)
