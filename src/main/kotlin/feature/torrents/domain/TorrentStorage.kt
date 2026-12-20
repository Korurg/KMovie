package com.github.korurg.feature.torrents.domain

/** Disk usage and limits shown on the torrents screen. */
data class TorrentStorage(
    /** Cache bytes. */
    val cacheBytes: Long = 0,
    /** Cache files. */
    val cacheFiles: Long = 0,
    /** Free bytes. */
    val freeBytes: Long = 0,
)
