package com.github.korurg.unit.feature.tmdb

import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TmdbCatalogRefreshServiceTest {

    private val zone = ZoneId.of("Europe/Moscow")
    private val savedAt = at(2026, 12, 21, 15, 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)

    private fun serviceAt(moment: ZonedDateTime): TmdbCatalogRefreshService =
        TmdbCatalogRefreshService(now = { moment })

    @Test
    fun `a title saved today is not refreshed again today`() {
        assertFalse(serviceAt(at(2026, 12, 21, 10, 0)).isDue(savedAt.toInstant().toEpochMilli()))
        assertFalse(serviceAt(at(2026, 12, 21, 23, 59)).isDue(savedAt.toInstant().toEpochMilli()))
    }

    @Test
    fun `a title is not refreshed before six in the morning`() {
        val saved = savedAt.toInstant().toEpochMilli()
        assertFalse(serviceAt(at(2026, 12, 22, 5, 59)).isDue(saved))
        assertTrue(serviceAt(at(2026, 12, 22, 6, 0)).isDue(saved))
    }

    @Test
    fun `a title saved yesterday is refreshed after six in the morning`() {
        assertTrue(serviceAt(at(2026, 12, 22, 10, 0)).isDue(savedAt.toInstant().toEpochMilli()))
    }

    @Test
    fun `an older title is also refreshed after six in the morning`() {
        val saved = at(2026, 12, 20, 23, 59).toInstant().toEpochMilli()
        assertTrue(serviceAt(at(2026, 12, 22, 10, 0)).isDue(saved))
    }

    @Test
    fun `the current time is exposed for saved timestamps`() {
        val current = at(2026, 12, 22, 10, 0)
        val service = serviceAt(current)
        assertTrue(service.currentTimeMillis() == current.toInstant().toEpochMilli())
    }
}
