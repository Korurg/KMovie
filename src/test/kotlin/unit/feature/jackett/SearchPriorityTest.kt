package com.github.korurg.unit.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Priority order: first available connection answers, lower ones are not touched. */
class SearchPriorityTest {

    private val first = RemoteJackettInstance(id = "a", url = "http://first", apiKey = "k1")
    private val second = RemoteJackettInstance(id = "b", url = "http://second", apiKey = "k2")

    @Test
    fun `the first available connection answers and the second is never prepared`() = runBlocking {
        val prepared = mutableListOf<String>()
        val service = SearchService(
            connectionsProvider = { listOf(first, second) },
            prepare = { connection ->
                prepared += connection.id
                PreparedJackett(if (connection.id == "a") "http://first" else "http://second", "k")
            },
            fetch = { target, _, _ ->
                SearchResults(emptyList(), emptyList()).also { assertEquals("http://first", target.url) }
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        service.search("dune")

        assertEquals(listOf("a"), prepared)
    }

    @Test
    fun `a failed higher priority connection falls through to the next one`() = runBlocking {
        val service = SearchService(
            connectionsProvider = { listOf(first, second) },
            prepare = { connection ->
                if (connection.id == "a") error("down")
                PreparedJackett("http://second", "k2")
            },
            fetch = { target, _, _ ->
                assertEquals("http://second", target.url)
                SearchResults(emptyList(), emptyList())
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        service.search("dune")
    }

    @Test
    fun `all connections failing reports unavailable instead of configured`() = runBlocking {
        val service = SearchService(
            connectionsProvider = { listOf(first, second) },
            prepare = { error("down") },
            fetch = { _, _, _ -> SearchResults(emptyList(), emptyList()) },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        assertFailsWith<JackettAllUnavailableException> {
            service.search("dune")
        }
    }

    @Test
    fun `an empty connection list is not configured`() = runBlocking {
        val service = SearchService(
            connectionsProvider = { emptyList() },
            prepare = { PreparedJackett("http://x", "k") },
            fetch = { _, _, _ -> SearchResults(emptyList(), emptyList()) },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        assertFailsWith<JackettNotConfiguredException> {
            service.search("dune")
        }
    }

    @Test
    fun `docker connection is prepared only when reached by priority`() = runBlocking {
        val docker = DockerJackettConnection(id = "d1", port = 9117)
        val service = SearchService(
            connectionsProvider = { listOf(first, docker) },
            prepare = { connection ->
                if (connection is DockerJackettConnection) error("docker must not be started")
                PreparedJackett("http://first", "k1")
            },
            fetch = { _, _, _ -> SearchResults(emptyList(), emptyList()) },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        service.search("dune")
    }

    @Test
    fun `priority indexers are queried in batches until a batch returns results`() = runBlocking {
        val connection = first.copy(
            indexerPriority = IndexerPriorityConfig(
                enabled = true,
                batchSize = 2,
                order = listOf("a", "b", "c", "d"),
            ),
        )
        val batches = mutableListOf<List<String>?>()
        val service = SearchService(
            connectionsProvider = { listOf(connection) },
            prepare = { PreparedJackett("http://first", "k1") },
            fetch = { _, _, ids ->
                batches += ids
                if (ids?.contains("c") == true) {
                    SearchResults(items = listOf(result("found")), failedIndexers = emptyList())
                } else {
                    SearchResults(items = emptyList(), failedIndexers = listOf("broken-${ids?.first()}"))
                }
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        val response = service.search("dune")

        assertEquals<List<List<String>?>>(listOf(listOf("a", "b"), listOf("c", "d")), batches)
        assertEquals(listOf("found"), response.items.map { it.title })
    }

    @Test
    fun `priority stops after the first non-empty batch`() = runBlocking {
        val connection = first.copy(
            indexerPriority = IndexerPriorityConfig(enabled = true, batchSize = 2, order = listOf("a", "b", "c", "d")),
        )
        val batches = mutableListOf<List<String>?>()
        val service = SearchService(
            connectionsProvider = { listOf(connection) },
            prepare = { PreparedJackett("http://first", "k1") },
            fetch = { _, _, ids ->
                batches += ids
                if (ids?.contains("a") == true) {
                    SearchResults(items = listOf(result("first")), failedIndexers = emptyList())
                } else {
                    SearchResults(items = listOf(result("later")), failedIndexers = emptyList())
                }
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        val response = service.search("dune")

        assertEquals<List<List<String>?>>(listOf(listOf("a", "b")), batches)
        assertEquals(listOf("first"), response.items.map { it.title })
    }

    @Test
    fun `a disabled priority sends one request without a tracker filter`() = runBlocking {
        val batches = mutableListOf<List<String>?>()
        val service = SearchService(
            connectionsProvider = { listOf(first) },
            prepare = { PreparedJackett("http://first", "k1") },
            fetch = { _, _, ids ->
                batches += ids
                SearchResults(items = emptyList(), failedIndexers = emptyList())
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )

        service.search("dune")

        assertEquals<List<List<String>?>>(listOf(null), batches)
    }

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
}
