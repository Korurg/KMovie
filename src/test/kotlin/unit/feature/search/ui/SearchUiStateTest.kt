package com.github.korurg.unit.feature.search.ui

import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.search.ui.SearchUiState
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The home search block is disposed when the user opens a title or switches screens,
 * so its state is an immutable snapshot held in the application-scoped holder. These
 * checks pin what "same state" means.
 */
class SearchUiStateTest {

    @Test
    fun `resetFilters clears filters but keeps query and results`() {
        val state = SearchUiState(
            query = "dune",
            appliedQuery = "dune",
            searched = true,
            category = "2000",
            quality = VideoQuality.P1080,
            season = 2,
            sort = SearchSortOption.SIZE,
        )

        val reset = state.resetFilters()

        assertFalse(reset.hasFilters)
        assertEquals("dune", reset.query)
        assertEquals("dune", reset.appliedQuery)
        assertTrue(reset.searched)
    }

    @Test
    fun `hasFilters is true as soon as anything is narrowed`() {
        val state = SearchUiState()
        assertFalse(state.hasFilters)

        assertTrue(state.copy(voice = "LostFilm").hasFilters)
        assertTrue(state.copy(descending = !SearchSortOption.PEERS.defaultDescending).hasFilters)
    }

    @Test
    fun `run key is stable for the same settings and changes with filters`() {
        val state = SearchUiState()
        val first = state.runKey("dune")
        assertEquals(first, state.runKey("dune"))

        val withQuality = state.copy(quality = VideoQuality.P2160)
        assertTrue(withQuality.runKey("dune") != first)

        val reset = withQuality.resetFilters()
        assertEquals(first, reset.runKey("dune"))

        val refreshed = reset.copy(refreshGeneration = reset.refreshGeneration + 1)
        assertTrue(refreshed.runKey("dune") != first)
        assertTrue(refreshed.runKey("other") != refreshed.runKey("dune"))
    }

    @Test
    fun `a changed studio rating triggers a new ranking run`() {
        val state = SearchUiState()
        val first = state.runKey("dune")

        val bumped = state.copy(rankingRevision = state.rankingRevision + 1)

        assertTrue(bumped.runKey("dune") != first)
    }

    @Test
    fun `returning to the screen must not look like a new search`() {
        val base = SearchUiState(query = "dune", appliedQuery = "dune", searched = true)
        val state = base.copy(lastRunKey = base.runKey("dune"))

        assertEquals("dune", state.query.trim())
        assertEquals(state.appliedQuery, state.query.trim())
        assertTrue(state.searched)
        assertEquals(state.lastRunKey, state.runKey("dune"))
    }
}
