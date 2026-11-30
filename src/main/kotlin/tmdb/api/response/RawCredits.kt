package com.github.korurg.tmdb.api.response

import kotlinx.serialization.Serializable

/** `credits` of a title: cast and crew. */
@Serializable
data class RawCredits(
    val cast: List<RawCastMember> = emptyList(),
    val crew: List<RawCrewMember> = emptyList(),
)
