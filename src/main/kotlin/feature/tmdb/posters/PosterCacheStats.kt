package com.github.korurg.feature.tmdb.posters

/** Snapshot for the settings screen: how much the cache holds and what it may hold. */
data class PosterCacheStats(
    /** Files. */
    val files: Int = 0,
    /** Bytes. */
    val bytes: Long = 0,
    /** Limit bytes. */
    val limitBytes: Long = 0,
) {
    /** Share. */
    val share: Float
        get() = if (limitBytes <= 0) 0f else (bytes.toDouble() / limitBytes).toFloat().coerceIn(0f, 1f)
}
