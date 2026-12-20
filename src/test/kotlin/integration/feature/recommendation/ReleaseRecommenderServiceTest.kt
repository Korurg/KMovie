package com.github.korurg.integration.feature.recommendation

import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.domain.AudioRatingPort
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.recommendation.domain.StudioPriority
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class ReleaseRecommenderServiceTest : RecommendationDatabaseFixture() {

    private fun result(
        title: String,
        bitrateMbps: Number,
        seeders: Long = 10,
        audio: List<String> = listOf("LostFilm"),
        seasons: List<Int> = emptyList(),
    ): SearchResult {
        val seconds = 600L
        return SearchResult(
            title = title,
            size = (bitrateMbps.toDouble() * 1_000_000.0 / 8.0 * seconds).toLong(),
            quality = VideoQuality.P1080,
            categories = listOf("5000"),
            audio = audio,
            seasons = seasons,
            seeders = seeders,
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

    private fun recommender(): ReleaseRecommenderService {
        val studio = checkNotNull(audioService.ensureStudio("LostFilm"))
        audioService.setRating(studio.id, 5)
        return ReleaseRecommenderService(configurationService, audioRatingPort())
    }

    @Test
    fun `rank puts the best release first and marks it in both sort modes`() = runBlocking {
        val recommender = recommender()
        val profile = recommender.profile()
        val fast = result("fast", bitrateMbps = 15, seeders = 50)
        val slow = result("slow", bitrateMbps = 90, seeders = 50)

        val recommended = recommender.rank(listOf(slow, fast), SortOption.RECOMMENDED, true, profile)
        val byPeers = recommender.rank(listOf(slow, fast), SortOption.PEERS, true, profile)

        assertEquals(listOf(fast.key, slow.key), recommended.ordered.map { it.key })
        assertEquals(fast.key, recommended.bestKey)
        assertEquals(ReleaseGrade.GOOD, recommended.evaluations.getValue(fast.key).speed.grade)
        assertEquals(listOf(slow.key, fast.key), byPeers.ordered.map { it.key })
        assertEquals(fast.key, byPeers.bestKey)
    }

    @Test
    fun `a changed speed limit changes the ranking`() = runBlocking {
        val recommender = recommender()
        val lowBitrate = result("low", bitrateMbps = 15, seeders = 50)
        val highBitrate = result("high", bitrateMbps = 30, seeders = 50, seasons = listOf(2))
        val results = listOf(lowBitrate, highBitrate)

        val tight = recommender.rank(
            results,
            SortOption.RECOMMENDED,
            true,
            recommender.profile(targetSeason = 2).copy(downloadSpeedMbps = 25),
        )
        val wide = recommender.rank(
            results,
            SortOption.RECOMMENDED,
            true,
            recommender.profile(targetSeason = 2).copy(downloadSpeedMbps = 100),
        )

        assertEquals(lowBitrate.key, tight.bestKey)
        assertEquals(highBitrate.key, wide.bestKey)
    }
}
