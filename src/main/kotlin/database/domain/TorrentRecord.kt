package com.github.korurg.database.domain

/** A stored torrent of the library. */
data class TorrentRecord(
    val id: Long,
    val hash: String,
    val title: String,
    val category: String?,
    val sizeBytes: Long?,
    val poster: String?,
    val addedAt: Long?,
    val createdAt: Long,
)
