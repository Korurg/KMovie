package com.github.korurg.database.domain.application

/** One stored playhead. */
data class WatchProgressRecord(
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
    /** Watch count. */
    val watchCount: Int,
    /** First watched at. */
    val firstWatchedAt: Long,
    /** Last watched at. */
    val lastWatchedAt: Long,
    /** Episode ID. */
    val episodeId: Long?,
    /** Audio studio ID. */
    val audioStudioId: Long?,
    /** Audio track index. */
    val audioTrackIndex: Int?,
)
