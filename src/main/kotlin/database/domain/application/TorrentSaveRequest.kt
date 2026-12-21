package com.github.korurg.database.domain.application

/** Fields of a TorrServer torrent to store, deduplicated by [hash]. */
data class TorrentSaveRequest(
    val hash: String,
    /** Title. */
    val title: String,
    /** Category. */
    val category: String? = null,
    /** Size bytes. */
    val sizeBytes: Long? = null,
    /** Poster. */
    val poster: String? = null,
    /** Added at. */
    val addedAt: Long? = null,
)
