package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One actor of a title's `credits.cast`. */
@Serializable
data class RawCastMember(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String = "",
    /** Character. */
    val character: String = "",
    /** Order. */
    val order: Int = 0,
    /** Profile path. */
    @SerialName("profile_path") val profilePath: String? = null,
)
