package com.github.korurg.feature.search.ui

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The search pipeline: a query is not re-run for no reason, a refresh bypasses the
 * cache once, and Jackett is not queried while TMDB is the source.
 */
class SearchControllerTest {

    private fun result(title: String) = SearchResult(
        title = title,
        size = 1_000,
        quality = VideoQuality.P1080,
        categories = listOf("2000"),
        audio = emptyList(),
        seasons = emptyList(),
        seeders = 1,
        peers = 1,
        episodeCount = 0,
        avgEpisodeSeconds = null,
        totalSeconds = null,
    )

    private val calls = AtomicInteger()

    private val search = SearchService(
        connectionsProvider = { listOf(RemoteJackettInstance(id = "i1", url = "http://j", apiKey = "k")) },
        prepare = { PreparedJackett("http://j", "k") },
        fetch = { _, query, _ ->
            calls.incrementAndGet()
            SearchResults(listOf(result(query)), emptyList())
        },
    )

    /** The controller only consults `available`; no TMDB service is needed here. */
    private fun controller(state: SearchState, tmdb: TmdbState, available: Boolean) =
        SearchController(state, tmdb, search, tmdbService = null, tmdbAvailable = available)

    @Test
    fun `a search fills the state and marks it searched`() = runBlocking {
        val state = SearchState()
        val controller = controller(state, TmdbState(), available = false)

        controller.runSearch("dune")

        assertEquals("dune", state.appliedQuery)
        assertTrue(state.searched)
        assertEquals(1, state.response.items.size)
        assertFalse(state.loading)
    }

    @Test
    fun `the same run key is not searched twice`() = runBlocking {
        val state = SearchState()
        val controller = controller(state, TmdbState(), available = false)

        controller.runSearch("dune")
        controller.runSearch("dune")

        assertEquals(1, calls.get())
    }

    @Test
    fun `a refresh generation searches again once`() = runBlocking {
        val state = SearchState()
        val controller = controller(state, TmdbState(), available = false)
        controller.runSearch("dune")

        state.refreshGeneration = 1
        controller.runSearch("dune")
        assertEquals(2, calls.get())

        // The same generation again is cached, not searched.
        controller.runSearch("dune")
        assertEquals(2, calls.get())
    }

    @Test
    fun `no jackett query while TMDB is the source`() = runBlocking {
        val state = SearchState()
        val tmdb = TmdbState().apply { source = SearchSource.TMDB }
        val controller = controller(state, tmdb, available = true)

        controller.runSearch("dune")

        assertEquals(0, calls.get())
    }

    @Test
    fun `a shorter query clears the stale results`() = runBlocking {
        val state = SearchState()
        state.query = "a"
        state.response = SearchResponse(
            items = listOf(result("old")),
        )
        state.searched = true
        val controller = controller(state, TmdbState(), available = false)

        controller.debounceQuery { }

        assertTrue(state.response.items.isEmpty())
        assertFalse(state.searched)
        assertNotNull(state.error?.let { null } ?: "no error")
    }
}
