package com.github.korurg.feature.title.domain

import com.github.korurg.shared.release.SearchResult

/** Request to play an episode file already present in the library. */
data class TitleEpisodePlayback(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path inside the torrent. */
    val filePath: String,
    /** File id reported by TorrServer. */
    val fileId: Int,
    /** Release the file came from, when the card still knows it. */
    val release: SearchResult?,
    /** Stored title the file belongs to. */
    val titleId: Long?,
    /** Season the file belongs to. */
    val seasonNumber: Int?,
    /** Start from the beginning even when progress says watched to the end. */
    val restartFromBeginning: Boolean,
)
