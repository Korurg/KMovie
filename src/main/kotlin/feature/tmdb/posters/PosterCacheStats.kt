package com.github.korurg.feature.tmdb.posters

/** Snapshot for the settings screen: how much the cache holds and what it may hold. */
data class PosterCacheStats(
    val files: Int = 0,
    val bytes: Long = 0,
    val limitBytes: Long = 0,
) {
    val share: Float
        get() = if (limitBytes <= 0) 0f else (bytes.toDouble() / limitBytes).toFloat().coerceIn(0f, 1f)
}
