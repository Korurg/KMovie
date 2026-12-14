package com.github.korurg.database.domain

/** One stored playhead. */
data class WatchProgressRecord(
    val torrentHash: String,
    val filePath: String,
    val fileIndex: Int,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val finished: Boolean,
    val watchCount: Int,
    val firstWatchedAt: Long,
    val lastWatchedAt: Long,
    val episodeId: Long?,
    val audioStudioId: Long?,
    val audioTrackIndex: Int?,
)
