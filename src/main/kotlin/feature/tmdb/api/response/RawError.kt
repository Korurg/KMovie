package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** TMDB's error body, used to tell a bad key from a blocked network. */
@Serializable
data class RawError(
    @SerialName("status_code") val statusCode: Int = 0,
    @SerialName("status_message") val statusMessage: String = "",
    val success: Boolean = false,
)
