package com.github.korurg.database.domain.application

/** A dubbing studio with its priority. */
data class AudioStudioRecord(
    /** Identifier. */
    val id: Long,
    /** Canonical name. */
    val canonicalName: String,
    /** Rating. */
    val rating: Int,
    /** Created at. */
    val createdAt: Long,
    /** Updated at. */
    val updatedAt: Long,
)
