package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of a title's `production_countries`. */
@Serializable
data class RawCountry(
    /** Iso. */
    @SerialName("iso_3166_1") val iso: String = "",
    /** Name. */
    val name: String = "",
)
