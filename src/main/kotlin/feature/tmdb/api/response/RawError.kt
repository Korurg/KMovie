package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** TMDB's error body, used to tell a bad key from a blocked network. */
@Serializable
data class RawError(
    /** Status code. */
    @SerialName("status_code") val statusCode: Int = 0,
    /** Status message. */
    @SerialName("status_message") val statusMessage: String = "",
    /** Whether success. */
    val success: Boolean = false,
)
