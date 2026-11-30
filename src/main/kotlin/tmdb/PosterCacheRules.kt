package com.github.korurg.tmdb.posters

/**
 * The file naming contract of the poster cache.
 *
 * One file per TMDB image path, revalidated after [MAX_AGE_DAYS] days and evicted
 * least-recently-used when the cache exceeds its budget. Kept apart from the I/O so
 * the policy can be tested without touching a disk.
 */
internal object PosterCacheRules {
    /** Posters are re-downloaded after 60 days, as the integration requires. */
    const val MAX_AGE_DAYS: Long = com.github.korurg.configuration.data.TmdbConfig.POSTER_MAX_AGE_DAYS

    const val MAX_AGE_MILLIS = MAX_AGE_DAYS * 24 * 60 * 60 * 1000

    /** `poster_path` from TMDB is a slash-prefixed path; flat names keep it portable. */
    fun fileName(imagePath: String, size: String): String {
        val cleaned = imagePath.trimStart('/').replace('/', '_')
        return "$size-$cleaned"
    }

    /** A cached file counts as usable while it is younger than the maximum age. */
    fun isFresh(ageMillis: Long): Boolean = ageMillis in 0 until MAX_AGE_MILLIS

    /**
     * Files to drop to get the cache under [limitBytes].
     *
     * Least recently used first: [PosterCacheEntry.lastUsedAt] is the last hit, not
     * the download time, so a poster shown every day survives while a stale one
     * from a single visit goes.
     */
    fun evict(entries: List<PosterCacheEntry>, limitBytes: Long): List<PosterCacheEntry> {
        var total = entries.sumOf { it.sizeBytes }
        if (total <= limitBytes) return emptyList()
        val doomed = mutableListOf<PosterCacheEntry>()
        for (entry in entries.sortedBy { it.lastUsedAt }) {
            if (total <= limitBytes) break
            doomed += entry
            total -= entry.sizeBytes
        }
        return doomed
    }
}
