package com.github.korurg.integration.feature.search.ui

import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SearchResults
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.domain.AudioRatingPort
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.recommendation.domain.StudioPriority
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
import com.github.korurg.feature.search.domain.SearchReleaseEvaluation
import com.github.korurg.feature.search.domain.SearchReleaseGrade
import com.github.korurg.feature.search.domain.SearchReleaseRanking
import com.github.korurg.feature.search.domain.SearchSeedersAssessment
import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.search.domain.SearchSpeedAssessment
import com.github.korurg.feature.search.domain.SearchStudioPriority
import com.github.korurg.feature.search.domain.SearchVoiceAssessment
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchPort
import com.github.korurg.feature.search.mapper.toJackettResult
import com.github.korurg.feature.search.mapper.toJackettSort
import com.github.korurg.feature.search.session.runSearch
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.integration.feature.recommendation.RecommendationDatabaseFixture
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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
        override fun studios(): List<StudioPriority> = audioService.studios().map { studio ->
            StudioPriority(studio.id, studio.canonicalName, studio.rating)
        }

        override fun preferredStudioId(titleId: Long): Long? = audioService.preferredForTitle(titleId)?.id
    }

    private fun rankingPort(recommender: ReleaseRecommenderService): SearchRankingPort = object : SearchRankingPort {
        override suspend fun profile(
            monitorSize: MonitorSize?,
            targetSeason: Int?,
            titleId: Long?,
        ): SearchRankingProfile {
            val profile = recommender.profile(monitorSize, targetSeason, titleId)
            return SearchRankingProfile(
                downloadSpeedMbps = profile.downloadSpeedMbps,
                studios = profile.studios.map { SearchStudioPriority(it.id, it.name, it.rating) },
                preferredStudioId = profile.preferredStudioId,
                monitorSize = profile.monitorSize,
                targetSeason = profile.targetSeason,
                preferredQuality = profile.preferredQuality,
            )
        }

        override fun rank(
            results: List<SearchRelease>,
            sort: SearchSortOption,
            descending: Boolean,
            profile: SearchRankingProfile,
        ): SearchReleaseRanking {
            val recommendationProfile = RecommendationProfile(
                downloadSpeedMbps = profile.downloadSpeedMbps,
                studios = profile.studios.map { StudioPriority(it.id, it.name, it.rating) },
                preferredStudioId = profile.preferredStudioId,
                monitorSize = profile.monitorSize,
                targetSeason = profile.targetSeason,
                preferredQuality = profile.preferredQuality,
            )
            val ranked = recommender.rank(
                results.map { it.toJackettResult() },
                sort.toJackettSort(),
                descending,
                recommendationProfile,
            )
            val byKey = results.associateBy { it.key }
            val ordered = ranked.ordered.mapNotNull { release -> byKey[release.key] }
            val evaluations = ranked.evaluations.mapValues { (_, evaluation) ->
                SearchReleaseEvaluation(
                    key = evaluation.key,
                    score = evaluation.score,
                    speed = SearchSpeedAssessment(
                        grade = evaluation.speed.grade.toSearchGrade(),
                        requiredMbps = evaluation.speed.requiredMbps,
                        limitMbps = evaluation.speed.limitMbps,
                        quality = evaluation.speed.quality,
                        exceedsTarget = evaluation.speed.exceedsTarget,
                        matchesTarget = evaluation.speed.matchesTarget,
                        preferredQuality = evaluation.speed.preferredQuality,
                        belowPreferred = evaluation.speed.belowPreferred,
                    ),
                    voice = SearchVoiceAssessment(
                        grade = evaluation.voice.grade.toSearchGrade(),
                        studioId = evaluation.voice.studioId,
                        studioName = evaluation.voice.studioName,
                        rating = evaluation.voice.rating,
                    ),
                    seeders = SearchSeedersAssessment(
                        grade = evaluation.seeders.grade.toSearchGrade(),
                        seeders = evaluation.seeders.seeders,
                    ),
                    seasonMatches = evaluation.seasonMatches,
                )
            }
            return SearchReleaseRanking(ordered, evaluations, ranked.bestKey)
        }
    }

    private fun screenService(ranking: SearchRankingPort): SearchScreenService {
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

    private val uhd = result("uhd", VideoQuality.P2160)
    private val hd = result("hd", VideoQuality.P1080)

    @Test
    fun `a changed monitor profile re-ranks the cached search result`() = runBlocking {
        val studio = checkNotNull(audioService.ensureStudio("LostFilm"))
        audioService.setRating(studio.id, 5)
        val recommender = ReleaseRecommenderService(configurationService, audioRatingPort())
        val service = screenService(rankingPort(recommender))
        val holder = SearchStateHolder(service, CoroutineScope(SupervisorJob() + testUnconfinedDispatcher()))

        holder.runSearch("dune", MonitorSize(widthPx = 1920, heightPx = 1080))

        assertEquals(1, calls.get())
        assertEquals(hd.key, holder.state.value.response.items.first().key)
        assertEquals(hd.key, holder.state.value.bestKey)

        holder.runSearch("dune", MonitorSize(widthPx = 3840, heightPx = 2160))

        assertEquals(1, calls.get(), "the Jackett answer must be reused from the cache")
        assertEquals(uhd.key, holder.state.value.response.items.first().key)
        assertEquals(uhd.key, holder.state.value.bestKey)
    }
}

private fun ReleaseGrade.toSearchGrade(): SearchReleaseGrade = when (this) {
    ReleaseGrade.GOOD -> SearchReleaseGrade.GOOD
    ReleaseGrade.WARNING -> SearchReleaseGrade.WARNING
    ReleaseGrade.BAD -> SearchReleaseGrade.BAD
    ReleaseGrade.UNKNOWN -> SearchReleaseGrade.UNKNOWN
}
