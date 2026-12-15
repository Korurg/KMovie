package com.github.korurg.feature.recommendation.domain

/** A known dubbing studio and the user's global rating of it. */
data class StudioPriority(
    val id: Long,
    val name: String,
    val rating: Int,
)
