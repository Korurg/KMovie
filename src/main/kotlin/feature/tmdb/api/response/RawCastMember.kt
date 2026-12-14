package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One actor of a title's `credits.cast`. */
@Serializable
data class RawCastMember(
    val id: Long = 0,
    val name: String = "",
    val character: String = "",
    val order: Int = 0,
    @SerialName("profile_path") val profilePath: String? = null,
)
