package com.github.korurg.feature.tmdb.posters

import java.nio.file.Path

/** Size and usage of one cached poster file. */
data class PosterCacheEntry(val path: Path, val sizeBytes: Long, val lastUsedAt: Long)
