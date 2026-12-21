package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.title.TitleScenarioSourcesService
import com.github.korurg.feature.title.TitleScreenService
import com.github.korurg.feature.title.domain.TitleAudioPort
import com.github.korurg.feature.title.domain.TitlePlaybackPort
import com.github.korurg.feature.title.domain.TitleRankingPort
import com.github.korurg.feature.title.domain.TitleRankingRequest
import com.github.korurg.feature.title.domain.TitleReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleReleaseGrade
import com.github.korurg.feature.title.domain.TitleReleaseRanking
import com.github.korurg.feature.title.domain.TitleScenarioPorts
import com.github.korurg.feature.title.domain.TitleSeedersAssessment
import com.github.korurg.feature.title.domain.TitleSpeedAssessment
import com.github.korurg.feature.title.domain.TitleVoiceAssessment
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.TitleWatchPort
import com.github.korurg.feature.title.mapper.toJackettSort
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.torrserver.TorrServerApiService
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import org.koin.dsl.module

/** Wires the title card's scenario facade to the library, audio, playback and ranking features. */
fun titleWiringModule() = module {
    single<TitleScreenService> {
        val audioService = get<AudioService>()
        val watchService = get<WatchReleaseService>()
        val addService = get<LibraryAddService>()
        val playbackService = get<PlaybackService>()
        val recommender = get<ReleaseRecommenderService>()
        TitleScreenScenarioService(
            sources = TitleScenarioSourcesService(
                titleService = get(),
                episodes = get<EpisodeCatalogService>(),
                catalog = get<TmdbCatalogService>(),
                search = get<SearchService>(),
                torrServer = get<TorrServerApiService>(),
            ),
            ports = TitleScenarioPorts(
                ranking = object : TitleRankingPort {
                    override suspend fun rank(request: TitleRankingRequest): TitleReleaseRanking {
                        fun ReleaseGrade.toOwn(): TitleReleaseGrade = when (this) {
                            ReleaseGrade.GOOD -> TitleReleaseGrade.GOOD
                            ReleaseGrade.WARNING -> TitleReleaseGrade.WARNING
                            ReleaseGrade.BAD -> TitleReleaseGrade.BAD
                            ReleaseGrade.UNKNOWN -> TitleReleaseGrade.UNKNOWN
                        }
                        val profile = recommender.profile(
                            monitorSize = request.monitorSize,
                            targetSeason = request.targetSeason,
                            titleId = request.titleId,
                        )
                        val ranking = recommender.rank(
                            request.results,
                            request.sort.toJackettSort(),
                            request.descending,
                            profile,
                        )
                        return TitleReleaseRanking(
                            ordered = ranking.ordered,
                            evaluations = ranking.evaluations.mapValues { (_, evaluation) ->
                                TitleReleaseEvaluation(
                                    key = evaluation.key,
                                    score = evaluation.score,
                                    speed = TitleSpeedAssessment(
                                        grade = evaluation.speed.grade.toOwn(),
                                        requiredMbps = evaluation.speed.requiredMbps,
                                        limitMbps = evaluation.speed.limitMbps,
                                        quality = evaluation.speed.quality,
                                        exceedsTarget = evaluation.speed.exceedsTarget,
                                        matchesTarget = evaluation.speed.matchesTarget,
                                        preferredQuality = evaluation.speed.preferredQuality,
                                        belowPreferred = evaluation.speed.belowPreferred,
                                    ),
                                    voice = TitleVoiceAssessment(
                                        grade = evaluation.voice.grade.toOwn(),
                                        studioId = evaluation.voice.studioId,
                                        studioName = evaluation.voice.studioName,
                                        rating = evaluation.voice.rating,
                                    ),
                                    seeders = TitleSeedersAssessment(
                                        grade = evaluation.seeders.grade.toOwn(),
                                        seeders = evaluation.seeders.seeders,
                                    ),
                                    seasonMatches = evaluation.seasonMatches,
                                )
                            },
                            bestKey = ranking.bestKey,
                        )
                    }
                },
                watch = object : TitleWatchPort {
                    override val inProgress = addService.inProgress

                    override suspend fun watch(
                        result: SearchResult,
                        titleId: Long?,
                        continued: EpisodeRef?,
                        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
                    ): TitleWatchOutcome = when (
                        val outcome = watchService.watch(result, titleId, continued, pickAudio)
                    ) {
                        WatchOutcome.Watching -> TitleWatchOutcome.Watching
                        is WatchOutcome.Failed -> TitleWatchOutcome.Failed(outcome.messageKey)
                    }
                },
                audio = object : TitleAudioPort {
                    override suspend fun optionsFor(result: SearchResult): List<AudioOption> =
                        audioService.optionsFor(result)

                    override suspend fun rate(option: AudioOption, rating: Int) {
                        audioService.rate(option, rating)
                    }
                },
                playback = object : TitlePlaybackPort {
                    override fun play(request: PlaybackRequest) = playbackService.play(request)

                    override val active = playbackService.active
                },
            ),
        )
    }
}
