package com.github.korurg.feature.search.domain

/** A known dubbing studio and the user's global rating of it. */
data class SearchStudioPriority(
    /** Identifier. */
    val id: Long,
    /** Name. */
    val name: String,
    /** Rating. */
    val rating: Int,
)
