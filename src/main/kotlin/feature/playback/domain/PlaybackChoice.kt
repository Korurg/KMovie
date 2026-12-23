package com.github.korurg.feature.playback.domain

/** Everything needed to persist the dubbing stream chosen for a file. */
data class PlaybackChoice(
    /** Torrent hash. */
    val hash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int,
    /** Title id, when known. */
    val titleId: Long?,
    /** Season number, when known. */
    val seasonNumber: Int?,
    /** Whether to remember the choice for [seasonNumber]. */
    val rememberForSeason: Boolean,
    /** Chosen stream. */
    val stream: VlcAudioStream,
    /** Streams of the current session. */
    val audioStreams: List<VlcAudioStream>,
)
