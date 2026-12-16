package com.github.korurg.feature.search.ui

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.recommendation.RecommendationDatabaseFixture
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchControllerRecommendationTest : RecommendationDatabaseFixture() {

    private val calls = AtomicInteger()

    private fun result(title: String, quality: VideoQuality): SearchResult {
        val seconds = 600L
        return SearchResult(
            title = title,
            size = (15.0 * 1_000_000.0 / 8.0 * seconds).toLong(),
            quality = quality,
            categories = listOf("5000"),
            audio = listOf("LostFilm"),
            seasons = emptyList(),
            seeders = 10,
            peers = 1,
            episodeCount = 1,
            avgEpisodeSeconds = seconds,
            totalSeconds = seconds,
        )
    }

    @Test
    fun `a changed monitor profile re-ranks the cached search result`() = runBlocking {
        val studio = checkNotNull(audioService.ensureStudio("LostFilm"))
        audioService.setRating(studio.id, 5)
        val uhd = result("uhd", VideoQuality.P2160)
        val hd = result("hd", VideoQuality.P1080)
        val service = SearchService(
            connectionsProvider = { listOf(RemoteJackettInstance(id = "i1", url = "http://j", apiKey = "k")) },
            prepare = { PreparedJackett("http://j", "k") },
            fetch = { _, _, _ ->
                calls.incrementAndGet()
                SearchResults(items = listOf(uhd, hd), failedIndexers = emptyList())
            },
        )
        val recommender = ReleaseRecommender(configurationService, audioService)
        val state = SearchState()
        val controller = SearchController(
            state = state,
            tmdbState = TmdbState(),
            service = service,
            tmdbService = null,
            tmdbAvailable = false,
            recommender = recommender,
        )

        controller.runSearch("dune", MonitorSize(widthPx = 1920, heightPx = 1080))

        assertEquals(1, calls.get())
        assertEquals(hd.key, state.response.items.first().key)
        assertEquals(hd.key, state.bestKey)

        controller.runSearch("dune", MonitorSize(widthPx = 3840, heightPx = 2160))

        assertEquals(1, calls.get(), "the Jackett answer must be reused from the cache")
        assertEquals(uhd.key, state.response.items.first().key)
        assertEquals(uhd.key, state.bestKey)
    }
}
