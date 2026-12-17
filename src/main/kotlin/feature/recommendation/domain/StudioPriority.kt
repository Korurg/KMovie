package com.github.korurg.feature.recommendation.domain

/** A known dubbing studio and the user's global rating of it. */
data class StudioPriority(
    /** Identifier. */
    val id: Long,
    /** Name. */
    val name: String,
    /** Rating. */
    val rating: Int,
)
