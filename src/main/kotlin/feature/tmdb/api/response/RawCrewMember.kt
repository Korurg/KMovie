package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.Serializable

/** One member of a title's `credits.crew`; only directors and creators are used. */
@Serializable
data class RawCrewMember(
    val id: Long = 0,
    val name: String = "",
    val job: String = "",
    val department: String = "",
)
