package com.github.korurg.unit.feature.tmdb

import com.github.korurg.feature.tmdb.posters.PosterCacheEntry
import com.github.korurg.feature.tmdb.posters.PosterCacheRules
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Poster cache policy: file naming, the 60-day freshness window and LRU eviction.
 *
 * The policy is tested apart from the disk so the rules are pinned without a file
 * system and a network.
 */
class PosterCacheRulesTest {

    @Test
    fun `poster cache lives 60 days`() {
        assertEquals(60L, PosterCacheRules.MAX_AGE_DAYS)
        assertTrue(PosterCacheRules.isFresh(0))
        assertTrue(PosterCacheRules.isFresh(PosterCacheRules.MAX_AGE_MILLIS - 1))
        assertFalse(PosterCacheRules.isFresh(PosterCacheRules.MAX_AGE_MILLIS))
        assertFalse(PosterCacheRules.isFresh(PosterCacheRules.MAX_AGE_MILLIS + 1))
        // A clock that went backwards must not keep a file forever.
        assertFalse(PosterCacheRules.isFresh(-1))
    }

    @Test
    fun `file names keep the size and flatten the path`() {
        assertEquals("w342-ab12cd.jpg", PosterCacheRules.fileName("/ab12cd.jpg", "w342"))
        assertEquals("w92-a_b_c.jpg", PosterCacheRules.fileName("/a/b/c.jpg", "w92"))
        // The same image at two widths must not collide.
        assertTrue(
            PosterCacheRules.fileName("/same.jpg", "w92") !=
                PosterCacheRules.fileName("/same.jpg", "w342"),
        )
    }

    @Test
    fun `eviction keeps the cache under the limit and drops the least recently used`() {
        val entries = listOf(
            entry("newest", size = 10, usedAt = 300),
            entry("oldest", size = 10, usedAt = 100),
            entry("middle", size = 10, usedAt = 200),
        )

        val doomed = PosterCacheRules.evict(entries, limitBytes = 20)

        assertEquals(listOf("oldest"), doomed.map { it.path.toString() })
        assertTrue(PosterCacheRules.evict(entries, limitBytes = 30).isEmpty())
        assertTrue(PosterCacheRules.evict(entries, limitBytes = 100).isEmpty())
    }

    @Test
    fun `eviction can drop several files to fit the limit`() {
        val entries = listOf(
            entry("a", size = 10, usedAt = 1),
            entry("b", size = 10, usedAt = 2),
            entry("c", size = 10, usedAt = 3),
        )

        val doomed = PosterCacheRules.evict(entries, limitBytes = 10)

        assertEquals(listOf("a", "b"), doomed.map { it.path.toString() })
    }

    private fun entry(name: String, size: Long, usedAt: Long) = PosterCacheEntry(
        path = Path.of(name),
        sizeBytes = size,
        lastUsedAt = usedAt,
    )
}
