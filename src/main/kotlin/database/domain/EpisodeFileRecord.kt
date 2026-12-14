package com.github.korurg.database.domain

/** A mapping of one torrent file to the episode it plays. */
data class EpisodeFileRecord(
    val torrentHash: String,
    val filePath: String,
    val fileIndex: Int,
    val episodeId: Long,
    val resolverVersion: Int,
)
