package com.github.korurg.feature.torrents.domain

/** Counters displayed by the torrents screen header. */
data class TorrentsStats(
    /** Total download speed. */
    val downloadSpeed: Double = 0.0,
    /** Total upload speed. */
    val uploadSpeed: Double = 0.0,
    /** Torrents loaded in memory. */
    val activeCount: Int = 0,
    /** All torrents. */
    val totalCount: Int = 0,
    /** Torrents that can occupy cache. */
    val cachingCount: Int = 0,
    /** Bytes on disk. */
    val cacheBytes: Long = 0,
    /** Free disk bytes. */
    val freeBytes: Long = 0,
    /** Cache limit per torrent. */
    val cacheLimitBytes: Long = 0,
    /** Worst-case cache budget. */
    val worstCaseBytes: Long = 0,
    /** Whether the worst case exceeds free disk space. */
    val overBudget: Boolean = false,
)
