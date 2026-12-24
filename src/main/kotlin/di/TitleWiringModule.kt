package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.EpisodeFilePlayback
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.domain.TitleAudioPort
import com.github.korurg.feature.title.domain.TitleCollectionPort
import com.github.korurg.feature.title.domain.TitleEpisodePlayback
import com.github.korurg.feature.title.domain.TitlePlaybackPort
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.TitleWatchPort
import com.github.korurg.feature.title.screen.TitleCardCollaborators
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.status.TitleStatus
import org.koin.dsl.module

/** Wires the title card's scenario to the library, audio, playback and ranking features. */
fun titleWiringModule() = module {
    single {
        val audioService = get<AudioService>()
        val watchService = get<WatchReleaseService>()
        val addService = get<LibraryAddService>()
        val playbackService = get<PlaybackService>()
        val collectionService = get<CollectionService>()
        TitleScreenScenarioService(
            titleService = get<TitleService>(),
            episodes = get<EpisodeCatalogService>(),
            catalog = get<TmdbCatalogService>(),
            search = get<SearchService>(),
            torrServer = get<TorrServerService>(),
            collaborators = TitleCardCollaborators(
                collection = object : TitleCollectionPort {
                    override suspend fun stateOf(titleId: Long) = collectionService.stateOf(titleId)

                    override suspend fun setStatus(titleId: Long, status: TitleStatus) =
                        collectionService.setStatus(titleId, status)

                    override suspend fun setFavorite(titleId: Long, favorite: Boolean) =
                        collectionService.setFavorite(titleId, favorite)
                },
                ranking = get(),
                watch = object : TitleWatchPort {
                    override val inProgress = addService.inProgress

                    override suspend fun watch(
                        result: SearchResult,
                        titleId: Long?,
                        continued: EpisodeRef?,
                        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
                        seasonNumber: Int?,
                    ): TitleWatchOutcome = when (
                        val outcome = watchService.watch(
                            result = result,
                            titleId = titleId,
                            continued = continued,
                            pickAudio = pickAudio,
                            seasonNumber = seasonNumber,
                        )
                    ) {
                        WatchOutcome.Watching -> TitleWatchOutcome.Watching
                        is WatchOutcome.Failed -> TitleWatchOutcome.Failed(outcome.reason.toTitleFailure())
                    }

                    override suspend fun watchEpisode(
                        result: SearchResult,
                        titleId: Long?,
                        episode: EpisodeRef,
                        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
                        seasonNumber: Int?,
                    ): TitleWatchOutcome = when (
                        val outcome = watchService.watchEpisode(
                            result = result,
                            titleId = titleId,
                            episode = episode,
                            pickAudio = pickAudio,
                            seasonNumber = seasonNumber,
                        )
                    ) {
                        WatchOutcome.Watching -> TitleWatchOutcome.Watching
                        is WatchOutcome.Failed -> TitleWatchOutcome.Failed(outcome.reason.toTitleFailure())
                    }

                    override suspend fun playEpisodeFile(
                        playback: TitleEpisodePlayback,
                        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
                    ): TitleWatchOutcome = when (
                        val outcome = watchService.playEpisodeFile(
                            playback = EpisodeFilePlayback(
                                torrentHash = playback.torrentHash,
                                filePath = playback.filePath,
                                fileId = playback.fileId,
                                result = playback.release,
                                titleId = playback.titleId,
                                seasonNumber = playback.seasonNumber,
                                restartFromBeginning = playback.restartFromBeginning,
                            ),
                            pickAudio = pickAudio,
                        )
                    ) {
                        WatchOutcome.Watching -> TitleWatchOutcome.Watching
                        is WatchOutcome.Failed -> TitleWatchOutcome.Failed(outcome.reason.toTitleFailure())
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

private fun LibraryFailure.toTitleFailure(): TitleWatchFailure = when (this) {
    LibraryFailure.NO_LINK -> TitleWatchFailure.NO_LINK
    LibraryFailure.IN_PROGRESS -> TitleWatchFailure.IN_PROGRESS
    LibraryFailure.SERVER_UNAVAILABLE -> TitleWatchFailure.SERVER_UNAVAILABLE
    LibraryFailure.REQUEST_REJECTED -> TitleWatchFailure.REQUEST_REJECTED
    LibraryFailure.UNEXPECTED -> TitleWatchFailure.UNEXPECTED
    LibraryFailure.NO_VIDEO -> TitleWatchFailure.NO_VIDEO
    LibraryFailure.EPISODE_NOT_FOUND -> TitleWatchFailure.EPISODE_NOT_FOUND
}
