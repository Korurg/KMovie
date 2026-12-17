package com.github.korurg.feature.tmdb.posters

import java.nio.file.Path

/** Size and usage of one cached poster file. */
data class PosterCacheEntry(
    /** Path. */
    val path: Path,
    /** Size bytes. */
    val sizeBytes: Long,
    /** Last used at. */
    val lastUsedAt: Long,
)
