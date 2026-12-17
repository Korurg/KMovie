package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `images` section of `/3/configuration`. */
@Serializable
data class RawImageConfiguration(
    /** Base URL. */
    @SerialName("base_url") val baseUrl: String = "",
    /** Secure base URL. */
    @SerialName("secure_base_url") val secureBaseUrl: String = "",
    /** Poster sizes. */
    @SerialName("poster_sizes") val posterSizes: List<String> = emptyList(),
    /** Backdrop sizes. */
    @SerialName("backdrop_sizes") val backdropSizes: List<String> = emptyList(),
)
