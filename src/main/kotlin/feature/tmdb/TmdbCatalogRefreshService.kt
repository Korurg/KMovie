package com.github.korurg.feature.tmdb

import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Decides when a stored TMDB title may be refreshed in the background.
 *
 * A title is refreshed at most once a day: on a later local date than its last save,
 * after [REFRESH_HOUR] local time. Opening the card before that hour or again on the
 * same day does not call TMDB.
 */
class TmdbCatalogRefreshService(private val now: () -> ZonedDateTime = { ZonedDateTime.now() }) {
    /** Current time in milliseconds, used for saved timestamps. */
    fun currentTimeMillis(): Long = now().toInstant().toEpochMilli()

    /** Whether a title last saved at [lastUpdatedAt] is due for a background refresh. */
    fun isDue(lastUpdatedAt: Long): Boolean {
        val current = now()
        val lastUpdatedDate = Instant.ofEpochMilli(lastUpdatedAt).atZone(current.zone).toLocalDate()
        return lastUpdatedDate.isBefore(current.toLocalDate()) &&
            !current.toLocalTime().isBefore(LocalTime.of(REFRESH_HOUR, 0))
    }

    private companion object {
        const val REFRESH_HOUR = 6
    }
}
