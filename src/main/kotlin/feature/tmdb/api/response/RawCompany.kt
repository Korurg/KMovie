package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of a title's `production_companies`. */
@Serializable
data class RawCompany(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String = "",
    /** TMDB logo path. */
    @SerialName("logo_path") val logoPath: String? = null,
    /** Origin country. */
    @SerialName("origin_country") val originCountry: String? = null,
)
