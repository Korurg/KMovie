package com.github.korurg.database.domain.application

/** A mapping of one torrent file to the episode it plays. */
data class EpisodeFileRecord(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Episode ID. */
    val episodeId: Long,
    /** Resolver version. */
    val resolverVersion: Int,
)
