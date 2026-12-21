package com.github.korurg.database.domain.application

/** A torrent file mapped to the episode it plays. */
data class EpisodeFileMappingRequest(
    /** Episode ID. */
    val episodeId: Long,
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Resolver version. */
    val resolverVersion: Int,
)
