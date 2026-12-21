package com.github.korurg.database.domain.application

/** Identifies the file a playback session starts on. */
data class WatchStartRequest(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Episode ID. */
    val episodeId: Long? = null,
    /** Audio studio ID. */
    val audioStudioId: Long? = null,
    /** Audio track index. */
    val audioTrackIndex: Int? = null,
)
