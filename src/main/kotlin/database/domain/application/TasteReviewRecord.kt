package com.github.korurg.database.domain.application

/** Stored taste survey card state of one title. */
data class TasteReviewRecord(
    /** Identifier. */
    val id: Long,
    /** Reviewed title identifier. */
    val titleId: Long,
    /** Rating from 0 to 10, or `null` when not set. */
    val rating: Int?,
    /** First rating time, or `null` until the first rating. */
    val ratedAt: Long?,
    /** When the card was last shown. */
    val shownAt: Long,
    /** When the card stops being shown. */
    val expiresAt: Long,
    /** Created at. */
    val createdAt: Long,
    /** Updated at. */
    val updatedAt: Long,
)
