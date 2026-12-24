package com.github.korurg.feature.recommendation

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.recommendation.mapper.studioId
import com.github.korurg.feature.recommendation.mapper.toStudioPriority
import com.github.korurg.shared.ranking.RecommendationProfile
import com.github.korurg.shared.ranking.ReleaseEvaluation
import com.github.korurg.shared.ranking.ReleaseRanking
import com.github.korurg.shared.ranking.ReleaseScorer
import com.github.korurg.shared.release.ReleaseSort
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Builds the scoring profile from live settings and evaluates a result page.
 *
 * Settings are read on every call, not captured once: changing the speed limit or
 * resizing the window must reorder the same cached Jackett answer without a new query.
 * The database read of studio ratings is off the caller thread, like the other audio
 * calls.
 */
class ReleaseRecommenderService(
    private val configuration: ConfigurationService,
    private val audio: AudioService,
    private val audioStudioSettings: AudioStudioSettingsService,
    private val scorer: ReleaseScorer = ReleaseScorer(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun profile(
        monitorSize: MonitorSize? = null,
        targetSeason: Int? = null,
        titleId: Long? = null,
    ): RecommendationProfile = withContext(ioDispatcher) {
        val studios = runCatching { audioStudioSettings.studios().map { it.toStudioPriority() } }
            .onFailure { logger.error(it) { "database: cannot read audio studios" } }
            .getOrDefault(emptyList())
        val preferred = titleId?.let { id ->
            runCatching { audio.preferredForTitle(id).studioId() }
                .onFailure { logger.error(it) { "database: cannot read the title's audio preference" } }
                .getOrNull()
        }
        RecommendationProfile(
            downloadSpeedMbps = configuration.appConfig.recommendationConfig.downloadSpeedMbps,
            studios = studios,
            preferredStudioId = preferred,
            monitorSize = monitorSize,
            targetSeason = targetSeason,
            preferredQuality = configuration.appConfig.recommendationConfig.preferredQuality
                ?.takeIf { it != VideoQuality.UNKNOWN },
        )
    }

    fun rank(
        results: List<SearchResult>,
        sort: ReleaseSort,
        descending: Boolean,
        profile: RecommendationProfile,
    ): ReleaseRanking {
        val evaluations = LinkedHashMap<String, ReleaseEvaluation>(results.size)
        results.forEach { result -> evaluations[result.key] = scorer.evaluate(result, profile) }
        val ordered = if (sort == ReleaseSort.RECOMMENDED) {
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
