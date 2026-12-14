package com.github.korurg.database.domain

/** A dubbing studio with its priority. */
data class AudioStudioRecord(
    val id: Long,
    val canonicalName: String,
    val rating: Int,
    val createdAt: Long,
    val updatedAt: Long,
)
