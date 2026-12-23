package com.github.korurg.integration.feature.search.ui

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.domain.AudioRatingPort
import com.github.korurg.feature.search.SearchPortsService
import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.SearchSourcesService
import com.github.korurg.feature.search.domain.SearchAudioPort
import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchFailureClassifier
import com.github.korurg.feature.search.domain.SearchLibraryPort
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchPort
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.integration.feature.recommendation.RecommendationDatabaseFixture
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.ranking.ReleaseRankingPort
import com.github.korurg.shared.ranking.StudioPriority
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchRecommendationRankingTest : RecommendationDatabaseFixture() {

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

    private fun audioRatingPort(): AudioRatingPort = object : AudioRatingPort {
        override fun studios(): List<StudioPriority> = audioSettingsService.studios().map { studio ->
            StudioPriority(studio.id, studio.canonicalName, studio.rating)
        }

        override fun preferredStudioId(titleId: Long): Long? = audioService.preferredForTitle(titleId)?.id
    }

    private fun screenService(ranking: ReleaseRankingPort): SearchScreenService {
        val search = SearchService(
            connectionsProvider = { listOf(RemoteJackettInstance(id = "i1", url = "http://j", apiKey = "k")) },
            prepare = { PreparedJackett("http://j", "k") },
            fetch = { _, _, _ ->
                calls.incrementAndGet()
                SearchResults(items = listOf(uhd, hd), failedIndexers = emptyList())
            },
            ioDispatcher = testUnconfinedDispatcher(),
        )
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
                availabilityOverride = false,
            ),
            ports = SearchPortsService(
                ranking = ranking,
                watchPort = object : SearchWatchPort {
                    override suspend fun watch(
                        result: SearchResult,
                        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
                    ): SearchWatchOutcome = SearchWatchOutcome.Watching
                },
                audioPort = object : SearchAudioPort {
                    override suspend fun optionsFor(result: SearchResult): List<AudioOption> = emptyList()

                    override suspend fun rate(option: AudioOption, rating: Int) = Unit
                },
                libraryPort = object : SearchLibraryPort {
                    override val inProgress = progress
                },
            ),
            ioDispatcher = testUnconfinedDispatcher(),
        )
    }

    private val uhd = result("uhd", VideoQuality.P2160)
    private val hd = result("hd", VideoQuality.P1080)

    @Test
    fun `a changed monitor profile re-ranks the cached search result`() = runBlocking {
        val studio = checkNotNull(audioService.ensureStudio("LostFilm"))
        audioSettingsService.setRating(studio.id, 5)
        val recommender = ReleaseRecommenderService(configurationService, audioRatingPort())
        val service = screenService(recommender)
        val holder = SearchStateHolder(service, CoroutineScope(SupervisorJob() + testUnconfinedDispatcher()))

        holder.onScreenEntered(MonitorSize(widthPx = 1920, heightPx = 1080))
        holder.onQueryChanged("dune")
        withTimeout(3_000) {
            holder.state.first { it.appliedQuery == "dune" && it.searched && !it.loading }
        }

        assertEquals(1, calls.get())
        assertEquals(hd.key, holder.state.value.response.items.first().key)
        assertEquals(hd.key, holder.state.value.bestKey)

        holder.onScreenExited()
        holder.onScreenEntered(MonitorSize(widthPx = 3840, heightPx = 2160))
        withTimeout(3_000) {
            holder.state.first {
                it.appliedQuery == "dune" && it.searched && !it.loading &&
                    it.response.items.first().key == uhd.key
            }
        }

        assertEquals(1, calls.get(), "the Jackett answer must be reused from the cache")
        assertEquals(uhd.key, holder.state.value.response.items.first().key)
        assertEquals(uhd.key, holder.state.value.bestKey)
    }
}
