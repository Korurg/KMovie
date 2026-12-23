package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.client.PlaybackStatusHooks
import com.github.korurg.feature.playback.domain.AudioSelectionPort
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.audio.AUDIO_RATING_DEFAULT
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import org.koin.dsl.module

private val wiringLogger = KotlinLogging.logger {}

/** Wires playback to audio, episodes and TorrServer across feature boundaries. */
fun playbackWiringModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val episodes = get<EpisodeRepository>()
        val audio = get<AudioService>()
        val statuses = lazy { get<CollectionService>() }
        val history = get<PlaybackHistoryRepository>()
        PlaybackHooks(
            executableProvider = { configuration.appConfig.vlcConfig.executablePath },
            // The mapping is written by the title card before playback starts; the
            // player only reads it back, and an unmapped file writes no episode.
            episodeResolver = { request ->
                runCatchingCancellable { episodes.fileMapping(request.torrentHash, request.filePath) }
                    .onFailure {
                        wiringLogger.error(it) { "database: cannot resolve episode mapping for playback" }
                    }
                    .getOrNull()?.episodeId
            },
            audio = object : AudioSelectionPort {
                override suspend fun preferredStudioForTitle(titleId: Long): Long? =
                    audio.preferredForTitle(titleId)?.id

                override suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long? =
                    audio.preferredForSeason(titleId, seasonNumber)?.id

                override suspend fun studioForStreamTitle(title: String?): Long? = audio.findStudioForTitle(title)?.id

                override suspend fun rememberStudioForStreamTitle(title: String?): Long? =
                    audio.rememberStreamTitle(title)?.id

                override suspend fun rememberTitleChoice(titleId: Long, studioId: Long) =
                    audio.rememberTitleChoice(titleId, studioId)

                override suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long) =
                    audio.rememberSeasonChoice(titleId, seasonNumber, studioId)

                override suspend fun optionsForStreams(streams: List<VlcAudioStream>): List<AudioOption> =
                    streams.mapIndexed { index, stream ->
                        val name = stream.title?.takeIf { it.isNotBlank() }
                            ?: stream.language?.takeIf { it.isNotBlank() }
                        audio.optionForName(name, index) ?: AudioOption(
                            studioId = null,
                            displayName = name ?: "Track ${index + 1}",
                            rating = AUDIO_RATING_DEFAULT,
                            audioTrackIndex = index,
                            matchedName = name.orEmpty(),
                        )
                    }

                override suspend fun rateOption(option: AudioOption, rating: Int) {
                    audio.rate(option, rating)
                }
            },
            titleResolver = { request ->
                runCatchingCancellable { history.titleOfFile(request.torrentHash, request.filePath)?.id }
                    .onFailure {
                        wiringLogger.error(it) { "database: cannot resolve title mapping for playback" }
                    }
                    .getOrNull()
            },
            status = PlaybackStatusHooks(
                onStarted = { titleId -> statuses.value.onPlaybackStarted(titleId) },
                onFinished = { titleId -> statuses.value.onPlaybackFinished(titleId) },
            ),
        )
    }
    single {
        PlaybackService(
            torrServer = get<TorrServerService>(),
            progress = get(),
            scope = get(),
            hooks = get(),
        )
    }
}
