package com.github.korurg.feature.episodes.domain

/** One name of the cast block: TMDB's credit, or nothing when there is no catalog. */
data class CardPerson(
    /** Name. */
    val name: String,
    /** Role. */
    val role: String?,
    /** Photo path. */
    val photoPath: String?,
)
