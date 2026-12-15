package com.github.korurg.feature.search.ui

import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The search screen is destroyed when the user switches to Settings, so its state
 * must be held above the switcher. These checks pin what "same state" means.
 */
class SearchStateTest {

    @Test
    fun `resetFilters clears filters but keeps query and results`() {
        val state = SearchState()
        state.query = "dune"
        state.appliedQuery = "dune"
        state.searched = true
        state.category = "2000"
        state.quality = VideoQuality.P1080
        state.season = 2
        state.sort = SortOption.SIZE

        state.resetFilters()

        assertFalse(state.hasFilters)
        assertEquals("dune", state.query)
        assertEquals("dune", state.appliedQuery)
        assertTrue(state.searched)
    }

    @Test
    fun `hasFilters is true as soon as anything is narrowed`() {
        val state = SearchState()
        assertFalse(state.hasFilters)

        state.voice = "LostFilm"
        assertTrue(state.hasFilters)

        state.resetFilters()
        state.descending = !SortOption.PEERS.defaultDescending
        assertTrue(state.hasFilters)
    }

    @Test
    fun `run key is stable for the same settings and changes with filters`() {
        val state = SearchState()
        val first = state.runKey("dune")
        assertEquals(first, state.runKey("dune"))

        state.quality = VideoQuality.P2160
        assertTrue(state.runKey("dune") != first)

        state.resetFilters()
        assertEquals(first, state.runKey("dune"))

        state.refreshGeneration++
        assertTrue(state.runKey("dune") != first)
        assertTrue(state.runKey("other") != state.runKey("dune"))
    }

    @Test
    fun `a changed studio rating triggers a new ranking run`() {
        val state = SearchState()
        val first = state.runKey("dune")

        state.rankingRevision++

        assertTrue(state.runKey("dune") != first)
    }

    @Test
    fun `returning to the screen must not look like a new search`() {
        val state = SearchState()
        state.query = "dune"
        state.appliedQuery = "dune"
        state.searched = true
        state.lastRunKey = state.runKey("dune")

        // What the screen checks on re-entry.
        assertEquals("dune", state.query.trim())
        assertEquals(state.appliedQuery, state.query.trim())
        assertTrue(state.searched)
        assertEquals(state.lastRunKey, state.runKey("dune"))
    }
}
