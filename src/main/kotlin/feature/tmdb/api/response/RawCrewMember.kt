package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.Serializable

/** One member of a title's `credits.crew`; only directors and creators are used. */
@Serializable
data class RawCrewMember(
    /** Identifier. */
    val id: Long = 0,
    /** Name. */
    val name: String = "",
    /** Job. */
    val job: String = "",
    /** Department. */
    val department: String = "",
)
