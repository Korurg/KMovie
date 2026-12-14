package com.github.korurg.feature.episodes.domain

/** One name of the cast block: TMDB's credit, or nothing when there is no catalog. */
data class CardPerson(
    val name: String,
    val role: String?,
    val photoPath: String?,
)
