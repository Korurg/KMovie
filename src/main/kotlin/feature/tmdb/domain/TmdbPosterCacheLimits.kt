package com.github.korurg.feature.tmdb.domain

import java.util.Locale

/** The poster cache budget bounds and the MiB text conversion used by settings. */
object TmdbPosterCacheLimits {
    /** Minimum cache budget in bytes. */
    const val MIN_BYTES: Long = 32L * 1024 * 1024

    /** Maximum cache budget in bytes. */
    const val MAX_BYTES: Long = 16L * 1024 * 1024 * 1024

    /** Digits the cache limit field accepts. */
    const val CACHE_LIMIT_DIGITS: Int = 6

    private const val MIB = 1024.0 * 1024.0

    fun formatMib(bytes: Long): String = String.format(Locale.ROOT, "%.0f", bytes / MIB)

    fun parseMib(text: String): Long? =
        text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * MIB).toLong() }

    fun isValid(bytes: Long): Boolean = bytes in MIN_BYTES..MAX_BYTES
}
