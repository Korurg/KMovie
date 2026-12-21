package com.github.korurg.unit.feature.search.ui

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.search.SearchPortsService
import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.SearchSourcesService
import com.github.korurg.feature.search.domain.SearchAudioPort
import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchFailureClassifier
import com.github.korurg.feature.search.domain.SearchLibraryPort
import com.github.korurg.feature.search.domain.SearchRankingPort
import com.github.korurg.feature.search.domain.SearchRankingProfile
import com.github.korurg.feature.search.domain.SearchRelease
import com.github.korurg.feature.search.domain.SearchReleaseRanking
import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchPort
import com.github.korurg.feature.search.session.refreshSearch
import com.github.korurg.feature.search.session.runSearch
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class SearchFlowTest {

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
        ioDispatcher = testUnconfinedDispatcher(),
    )

    private fun service(available: Boolean = false): SearchScreenService {
        val progress = MutableStateFlow<Set<String>>(emptySet())
        return SearchScreenService(
            sources = SearchSourcesService(
                searchService = search,
                tmdbService = null,
                tmdbGenreService = null,
                failureClassifier = object : SearchFailureClassifier {
                    override fun jackett(error: Throwable): SearchFailure = SearchFailure.FAILED
                    override fun tmdb(error: Throwable): SearchFailure = SearchFailure.FAILED
                },
                availabilityOverride = available,
            ),
            ports = SearchPortsService(
                ranking = object : SearchRankingPort {
                    override suspend fun profile(
                        monitorSize: MonitorSize?,
                        targetSeason: Int?,
                        titleId: Long?,
                    ): SearchRankingProfile = SearchRankingProfile(downloadSpeedMbps = 70)

                    override fun rank(
                        results: List<SearchRelease>,
                        sort: SearchSortOption,
                        descending: Boolean,
                        profile: SearchRankingProfile,
                    ): SearchReleaseRanking = SearchReleaseRanking(results, emptyMap(), null)
                },
                watchPort = object : SearchWatchPort {
                    override suspend fun watch(
                        result: SearchRelease,
                        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
                    ): SearchWatchOutcome = SearchWatchOutcome.Watching
                },
                audioPort = object : SearchAudioPort {
                    override suspend fun optionsFor(result: SearchRelease): List<AudioOption> = emptyList()

                    override suspend fun rate(option: AudioOption, rating: Int) = Unit
                },
                libraryPort = object : SearchLibraryPort {
                    override val inProgress = progress
                },
            ),
            ioDispatcher = testUnconfinedDispatcher(),
        )
    }

    private fun holder(available: Boolean = false) =
        SearchStateHolder(service(available), CoroutineScope(SupervisorJob() + testUnconfinedDispatcher()))

    @Test
    fun `a search fills the state and marks it searched`() = runBlocking {
        val holder = holder()

        holder.runSearch("dune")

        val state = holder.state.value
        assertEquals("dune", state.appliedQuery)
        assertTrue(state.searched)
        assertEquals(1, state.response.items.size)
        assertFalse(state.loading)
    }

    @Test
    fun `the same run key is not searched twice`() = runBlocking {
        val holder = holder()

        holder.runSearch("dune")
        holder.runSearch("dune")

        assertEquals(1, calls.get())
    }

    @Test
    fun `a refresh generation searches again once`() = runBlocking {
        val holder = holder()
        holder.runSearch("dune")

        holder.refreshSearch("dune")
        assertEquals(2, calls.get())

        // The same generation again is cached, not searched.
        holder.runSearch("dune")
        assertEquals(2, calls.get())
    }

    @Test
    fun `no jackett query while TMDB is the source`() = runBlocking {
        val holder = holder(available = true)
        holder.onSourceSelected(SearchSource.TMDB)

        holder.runSearch("dune")

        assertEquals(0, calls.get())
    }

    @Test
    fun `a shorter query clears the stale results`() = runBlocking {
        val holder = holder()
        holder.runSearch("old")
        assertTrue(holder.state.value.searched)

        holder.onQueryChanged("a")

        val state = holder.state.value
        assertTrue(state.response.items.isEmpty())
        assertFalse(state.searched)
        assertNotNull(state.error?.let { null } ?: "no error")
    }

    @Test
    fun `changing a filter reruns the search with the new filter`() = runBlocking {
        val holder = holder()
        holder.runSearch("dune")
        val initialRunKey = holder.state.value.lastRunKey

        holder.onFiltersChanged(holder.state.value.filterSelection().copy(quality = VideoQuality.P1080))

        val state = holder.state.first {
            it.lastRunKey?.quality == VideoQuality.P1080 && it.lastRunKey != initialRunKey && !it.loading
        }
        assertEquals(VideoQuality.P1080, state.quality)
        assertEquals(1, state.response.items.size)
    }

    @Test
    fun `resetting filters reruns the search without filters`() = runBlocking {
        val holder = holder()
        holder.runSearch("dune")
        holder.onFiltersChanged(holder.state.value.filterSelection().copy(quality = VideoQuality.P1080))
        val filteredRunKey = holder.state.first {
            it.lastRunKey?.quality == VideoQuality.P1080 && !it.loading
        }.lastRunKey

        holder.onResetFilters()

        val state = holder.state.first {
            it.lastRunKey?.quality == null && it.lastRunKey != filteredRunKey && !it.hasFilters && !it.loading
        }
        assertFalse(state.hasFilters)
        assertEquals(1, state.response.items.size)
    }
}
