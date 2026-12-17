package com.github.korurg.feature.torrserver.domain

/** Disk usage and limits shown on the torrents screen. */
data class StorageInfo(
    /** Cache bytes. */
    val cacheBytes: Long = 0,
    /** Cache files. */
    val cacheFiles: Long = 0,
    /** Free bytes. */
    val freeBytes: Long = 0,
)
