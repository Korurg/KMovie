package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.recommendation.domain.StudioPriority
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
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.window.MonitorSize
import org.koin.dsl.module

/** Adapters wiring search ports to the recommendation, library and audio features. */
fun searchWiringModule() = module {
    single<SearchRankingPort> {
        val recommender = get<ReleaseRecommenderService>()
        object : SearchRankingPort {
            override suspend fun profile(
                monitorSize: MonitorSize?,
                targetSeason: Int?,
                titleId: Long?,
            ): SearchRankingProfile {
                val profile = recommender.profile(monitorSize, targetSeason, titleId)
                return SearchRankingProfile(
                    downloadSpeedMbps = profile.downloadSpeedMbps,
                    studios = profile.studios.map { studio ->
                        SearchStudioPriority(studio.id, studio.name, studio.rating)
                    },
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
                    studios = profile.studios.map { studio ->
                        StudioPriority(studio.id, studio.name, studio.rating)
                    },
                    preferredStudioId = profile.preferredStudioId,
                    monitorSize = profile.monitorSize,
                    targetSeason = profile.targetSeason,
                    preferredQuality = profile.preferredQuality,
                )
                val ranked = recommender.rank(
                    results = results.map { release -> release.toJackettResult() },
                    sort = sort.toJackettSort(),
                    descending = descending,
                    profile = recommendationProfile,
                )
                val byKey = results.associateBy { release -> release.key }
                val ordered = ranked.ordered.mapNotNull { release -> byKey[release.key] }
                val evaluations = ranked.evaluations.mapValues { (_, evaluation) ->
                    SearchReleaseEvaluation(
                        key = evaluation.key,
                        score = evaluation.score,
                        speed = SearchSpeedAssessment(
                            grade = mapGrade(evaluation.speed.grade),
                            requiredMbps = evaluation.speed.requiredMbps,
                            limitMbps = evaluation.speed.limitMbps,
                            quality = evaluation.speed.quality,
                            exceedsTarget = evaluation.speed.exceedsTarget,
                            matchesTarget = evaluation.speed.matchesTarget,
                            preferredQuality = evaluation.speed.preferredQuality,
                            belowPreferred = evaluation.speed.belowPreferred,
                        ),
                        voice = SearchVoiceAssessment(
                            grade = mapGrade(evaluation.voice.grade),
                            studioId = evaluation.voice.studioId,
                            studioName = evaluation.voice.studioName,
                            rating = evaluation.voice.rating,
                        ),
                        seeders = SearchSeedersAssessment(
                            grade = mapGrade(evaluation.seeders.grade),
                            seeders = evaluation.seeders.seeders,
                        ),
                        seasonMatches = evaluation.seasonMatches,
                    )
                }
                return SearchReleaseRanking(ordered = ordered, evaluations = evaluations, bestKey = ranked.bestKey)
            }

            private fun mapGrade(grade: ReleaseGrade): SearchReleaseGrade = when (grade) {
                ReleaseGrade.GOOD -> SearchReleaseGrade.GOOD
                ReleaseGrade.WARNING -> SearchReleaseGrade.WARNING
                ReleaseGrade.BAD -> SearchReleaseGrade.BAD
                ReleaseGrade.UNKNOWN -> SearchReleaseGrade.UNKNOWN
            }
        }
    }
    single<SearchWatchPort> {
        val watch = get<WatchReleaseService>()
        object : SearchWatchPort {
            override suspend fun watch(
                result: SearchRelease,
                pickAudio: suspend (List<AudioOption>) -> AudioOption?,
            ): SearchWatchOutcome = when (val outcome = watch.watch(result.toJackettResult(), pickAudio = pickAudio)) {
                WatchOutcome.Watching -> SearchWatchOutcome.Watching
                is WatchOutcome.Failed -> SearchWatchOutcome.Failed(outcome.messageKey)
            }
        }
    }
    single<SearchAudioPort> {
        val audio = get<AudioService>()
        object : SearchAudioPort {
            override suspend fun optionsFor(result: SearchRelease): List<AudioOption> =
                audio.optionsFor(result.toJackettResult())

            override suspend fun rate(option: AudioOption, rating: Int) {
                audio.rate(option, rating)
            }
        }
    }
    single<SearchLibraryPort> {
        val add = get<LibraryAddService>()
        object : SearchLibraryPort {
            override val inProgress = add.inProgress
        }
    }
    single<SearchFailureClassifier> {
        object : SearchFailureClassifier {
            override fun jackett(error: Throwable): SearchFailure = when (error) {
                is JackettNotConfiguredException -> SearchFailure.NOT_CONFIGURED
                is JackettAllUnavailableException -> SearchFailure.UNAVAILABLE
                else -> SearchFailure.FAILED
            }

            override fun tmdb(error: Throwable): SearchFailure = when (error) {
                is TmdbUnreachableException -> SearchFailure.UNREACHABLE
                else -> SearchFailure.FAILED
            }
        }
    }
}
