package com.github.korurg.unit.feature.jackett

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The cache is what keeps a settings round trip from re-querying Jackett; a refresh
 * must bypass it exactly once, not for the rest of the session.
 */
class SearchServiceTest {

    private val instance = RemoteJackettInstance(id = "i1", url = "http://jackett.local:9117", apiKey = "key")
    private val calls = AtomicInteger()

    private val service = SearchService(
        connectionsProvider = { listOf(instance) },
        prepare = { PreparedJackett("http://jackett.local:9117", "key") },
        fetch = { _, query, _ ->
            calls.incrementAndGet()
            SearchResults(items = listOf(result(query)), failedIndexers = emptyList())
        },
        ioDispatcher = testUnconfinedDispatcher(),
    )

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

    @Test
    fun `a second search of the same query is served from the cache`() = runBlocking {
        service.search("dune")
        service.search("dune")

        assertEquals(1, calls.get())
    }

    @Test
    fun `a refresh bypasses the cache once and the next search caches again`() = runBlocking {
        service.search("dune")
        // The refresh button after the first search: generation 1.
        service.search("dune", generation = 1)
        assertEquals(2, calls.get())

        // A later search without a newer generation reads the cache: it must not keep
        // calling Jackett just because a refresh happened earlier in the session.
        service.search("dune", generation = 1)
        assertEquals(2, calls.get())

        // The next press of refresh is a new generation and bypasses the cache again.
        service.search("dune", generation = 2)
        assertEquals(3, calls.get())
    }

    @Test
    fun `the same query with a new generation fetches again`() = runBlocking {
        service.search("dune", generation = 0)
        service.search("dune", generation = 5)

        assertEquals(2, calls.get())
    }

    @Test
    fun `filters do not re-query Jackett`() = runBlocking {
        service.search("dune")
        service.search("dune", sort = SortOption.QUALITY, descending = true)

        assertEquals(1, calls.get())
    }
}
