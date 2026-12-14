package com.github.korurg.feature.tmdb.posters

/** Size and usage of one cached poster file. */
data class PosterCacheEntry(
    val path: java.nio.file.Path,
    val sizeBytes: Long,
    val lastUsedAt: Long,
)
