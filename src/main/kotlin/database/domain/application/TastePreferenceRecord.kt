package com.github.korurg.database.domain.application

/** Raw preference score of one taste property. */
data class TastePreferenceRecord(
    /** Property identifier. */
    val propertyId: Long,
    /** Stable property code. */
    val code: String,
    /** Raw score sum. */
    val score: Int,
    /** Number of selected statements affecting the property. */
    val answersCount: Int,
    /** Updated at. */
    val updatedAt: Long,
)
