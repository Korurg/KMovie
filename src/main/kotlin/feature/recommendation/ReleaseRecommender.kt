package com.github.korurg.feature.recommendation

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.recommendation.domain.ReleaseRanking
import com.github.korurg.feature.recommendation.domain.StudioPriority
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds the scoring profile from live settings and evaluates a result page.
 *
 * Settings are read on every call, not captured once: changing the speed limit or
 * resizing the window must reorder the same cached Jackett answer without a new query.
 * The database read of studio ratings is off the caller thread, like the other audio
 * calls.
 */
class ReleaseRecommender(
    private val configuration: ConfigurationService,
    private val audio: AudioService,
    private val scorer: ReleaseScorer = ReleaseScorer(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun profile(
        monitorSize: MonitorSize? = null,
        targetSeason: Int? = null,
        titleId: Long? = null,
    ): RecommendationProfile = withContext(ioDispatcher) {
        val studios = runCatching { audio.studios() }.getOrDefault(emptyList())
        val preferred = titleId?.let { id -> runCatching { audio.preferredForTitle(id)?.id }.getOrNull() }
        RecommendationProfile(
            downloadSpeedMbps = configuration.appConfig.recommendationConfig.downloadSpeedMbps,
            studios = studios.map { StudioPriority(it.id, it.canonicalName, it.rating) },
            preferredStudioId = preferred,
            monitorSize = monitorSize,
            targetSeason = targetSeason,
            preferredQuality = configuration.appConfig.recommendationConfig.preferredQuality
                ?.takeIf { it != VideoQuality.UNKNOWN },
        )
    }

    fun rank(
        results: List<SearchResult>,
        sort: SortOption,
        descending: Boolean,
        profile: RecommendationProfile,
    ): ReleaseRanking {
        val evaluations = LinkedHashMap<String, ReleaseEvaluation>(results.size)
        results.forEach { result -> evaluations[result.key] = scorer.evaluate(result, profile) }
        val ordered = if (sort == SortOption.RECOMMENDED) {
            val scoreOf: (SearchResult) -> Double = { evaluations[it.key]?.score ?: Double.NEGATIVE_INFINITY }
            results.sortedWith(
                if (descending) compareByDescending(scoreOf) else compareBy(scoreOf),
            )
        } else {
            results
        }
        val bestKey = evaluations.maxByOrNull { it.value.score }?.key
        return ReleaseRanking(ordered = ordered, evaluations = evaluations, bestKey = bestKey)
    }
}
