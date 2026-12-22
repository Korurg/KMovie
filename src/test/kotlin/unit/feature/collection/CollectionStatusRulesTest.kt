package com.github.korurg.unit.feature.collection

import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.CollectionTitleSignal
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Pure status derivation used for playback completion and legacy-history initialization. */
class CollectionStatusRulesTest {

    private fun film(started: Boolean = true, completed: Boolean = false) = CollectionTitleSignal(
        mediaType = MediaType.MOVIE,
        started = started,
        completed = completed,
    )

    private fun series(
        started: Boolean = true,
        completed: Boolean = false,
        hasTmdbEpisodes: Boolean = true,
        tmdbEnded: Boolean? = false,
    ) = CollectionTitleSignal(
        mediaType = MediaType.TV,
        started = started,
        completed = completed,
        hasTmdbEpisodes = hasTmdbEpisodes,
        tmdbEnded = tmdbEnded,
    )

    @Test
    fun `an unstarted film has no status`() {
        assertNull(CollectionStatusRules.statusOf(film(started = false)))
    }

    @Test
    fun `a started film is watching`() {
        assertEquals(TitleStatus.WATCHING, CollectionStatusRules.statusOf(film()))
    }

    @Test
    fun `a completed film is watched`() {
        assertEquals(TitleStatus.WATCHED, CollectionStatusRules.statusOf(film(completed = true)))
    }

    @Test
    fun `an unstarted series has no status`() {
        assertNull(CollectionStatusRules.statusOf(series(started = false, completed = false)))
    }

    @Test
    fun `a partially watched series stays watching`() {
        assertEquals(TitleStatus.WATCHING, CollectionStatusRules.statusOf(series(completed = false)))
    }

    @Test
    fun `a fully watched ongoing series awaits continuation`() {
        assertEquals(
            TitleStatus.AWAITING,
            CollectionStatusRules.statusOf(series(completed = true, tmdbEnded = false)),
        )
    }

    @Test
    fun `a fully watched ended series is watched`() {
        assertEquals(
            TitleStatus.WATCHED,
            CollectionStatusRules.statusOf(series(completed = true, tmdbEnded = true)),
        )
    }

    @Test
    fun `a fully watched series with unknown TMDB status is watched`() {
        assertEquals(
            TitleStatus.WATCHED,
            CollectionStatusRules.statusOf(series(completed = true, tmdbEnded = null)),
        )
    }

    @Test
    fun `a series without TMDB episodes falls back to watched when completed`() {
        assertEquals(
            TitleStatus.WATCHED,
            CollectionStatusRules.statusOf(
                series(completed = true, hasTmdbEpisodes = false, tmdbEnded = null),
            ),
        )
    }

    @Test
    fun `a series without TMDB episodes stays watching while incomplete`() {
        assertEquals(
            TitleStatus.WATCHING,
            CollectionStatusRules.statusOf(
                series(completed = false, hasTmdbEpisodes = false, tmdbEnded = false),
            ),
        )
    }

    @Test
    fun `completed history gets a status even without the started flag`() {
        assertEquals(TitleStatus.WATCHED, CollectionStatusRules.statusOf(film(started = false, completed = true)))
        assertEquals(
            TitleStatus.AWAITING,
            CollectionStatusRules.statusOf(series(started = false, completed = true, tmdbEnded = false)),
        )
    }
}
