package com.github.korurg.database.domain.application

/** A stored torrent of the library. */
data class TorrentRecord(
    /** Identifier. */
    val id: Long,
    /** Hash. */
    val hash: String,
    /** Title. */
    val title: String,
    /** Category. */
    val category: String?,
    /** Size bytes. */
    val sizeBytes: Long?,
    /** Poster. */
    val poster: String?,
    /** Added at. */
    val addedAt: Long?,
    /** Created at. */
    val createdAt: Long,
)
