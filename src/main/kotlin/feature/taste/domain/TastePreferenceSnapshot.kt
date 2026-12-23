package com.github.korurg.feature.taste.domain

/** One property's preference snapshot for future recommendations. */
data class TastePreferenceSnapshot(
    /** Property identifier. */
    val propertyId: Long,
    /** Stable property code. */
    val code: String,
    /** Raw score sum. */
    val score: Int,
    /** Number of selected statements affecting the property. */
    val answersCount: Int,
    /** Normalized preference in `[-1; 1]`. */
    val preference: Double,
)
