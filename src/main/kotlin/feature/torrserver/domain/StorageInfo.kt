package com.github.korurg.feature.torrserver.domain

/** Disk usage and limits shown on the torrents screen. */
data class StorageInfo(
    val cacheBytes: Long = 0,
    val cacheFiles: Long = 0,
    val freeBytes: Long = 0,
)
