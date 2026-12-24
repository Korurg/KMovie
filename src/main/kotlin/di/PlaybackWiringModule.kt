package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.client.PlaybackStatusHooks
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import org.koin.dsl.module

private val wiringLogger = KotlinLogging.logger {}

/** Wires playback to episodes and TorrServer across feature boundaries. */
fun playbackWiringModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val episodes = get<EpisodeRepository>()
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
            audio = get(),
        )
    }
}
