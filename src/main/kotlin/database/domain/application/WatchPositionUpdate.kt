package com.github.korurg.database.domain.application

/** A playhead report stored for a torrent file. */
data class WatchPositionUpdate(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Position seconds. */
    val positionSeconds: Int,
    /** Duration seconds. */
    val durationSeconds: Int,
    /** Whether finished. */
    val finished: Boolean,
    /** Episode ID. */
    val episodeId: Long? = null,
    /** Audio studio ID. */
    val audioStudioId: Long? = null,
    /** Audio track index. */
    val audioTrackIndex: Int? = null,
)
