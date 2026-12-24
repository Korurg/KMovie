package com.github.korurg.feature.library.domain

import com.github.korurg.shared.release.SearchResult

/** An episode file already in the library that should start after choosing its dubbing. */
data class EpisodeFilePlayback(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path inside the torrent. */
    val filePath: String,
    /** File id reported by TorrServer. */
    val fileId: Int,
    /** Release the file came from, when the card still knows it. */
    val result: SearchResult?,
    /** Stored title the file belongs to. */
    val titleId: Long?,
    /** Season the file belongs to. */
    val seasonNumber: Int?,
    /** Start from the beginning even when progress says watched to the end. */
    val restartFromBeginning: Boolean,
)
