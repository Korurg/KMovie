package com.github.korurg.unit.feature.jackett

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchSeasonFilterTest {

    private fun result(title: String, seasons: List<Int>): SearchResult = SearchResult(
        title = title,
        size = 1_000,
        quality = VideoQuality.P1080,
        categories = listOf("5000"),
        audio = emptyList(),
        seasons = seasons,
        seeders = 10,
        peers = 1,
        episodeCount = 0,
        avgEpisodeSeconds = null,
        totalSeconds = null,
    )

    private val service = SearchService(
        connectionsProvider = { listOf(RemoteJackettInstance(id = "i1", url = "http://j", apiKey = "k")) },
        prepare = { PreparedJackett("http://j", "k") },
        fetch = { _, _, _ ->
            SearchResults(
                items = listOf(
                    result("season one", listOf(1)),
                    result("season two", listOf(2)),
                    result("seasonless", emptyList()),
                ),
                failedIndexers = emptyList(),
            )
        },
        ioDispatcher = testUnconfinedDispatcher(),
    )

    @Test
    fun `a season filter keeps matching and unknown-season releases`() = runBlocking {
        val response = service.search("show", filters = SearchFilters(season = 2), sort = SortOption.RECOMMENDED)

        assertEquals(listOf("season two", "seasonless"), response.items.map { it.title })
    }
}
