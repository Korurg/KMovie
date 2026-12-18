package com.github.korurg.feature.playback.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.playback.AudioSelectionPort
import com.github.korurg.feature.playback.PlaybackHooks
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.ResumePoints
import com.github.korurg.feature.playback.VlcLocator
import io.github.oshai.kotlinlogging.KotlinLogging
import org.koin.dsl.module

private val playerLogger = KotlinLogging.logger {}

/**
 * Wires the audio feature into the player's minimal port.
 *
 * The player depends on [AudioSelectionPort]; this adapter is the only place that
 * knows both sides, so `playback` no longer imports `audio`.
 */
private class AudioSelectionPortAdapter(private val audio: AudioService) : AudioSelectionPort {
    override suspend fun preferredStudioForTitle(titleId: Long): Long? = audio.preferredForTitle(titleId)?.id
    override suspend fun studioForStreamTitle(title: String?): Long? = audio.findStudioForTitle(title)?.id
    override suspend fun rememberStudioForStreamTitle(title: String?): Long? = audio.rememberStreamTitle(title)?.id
    override suspend fun rememberTitleChoice(titleId: Long, studioId: Long) =
        audio.rememberTitleChoice(titleId, studioId)
}

fun playerModule() = module {
    single { WatchProgressRepository(get()) }
    single { ResumePoints(get()) }
    single { VlcLocator() }
    single {
        PlaybackService(
            client = get(),
            progress = get(),
            scope = get(),
            hooks = PlaybackHooks(
                executableProvider = { get<ConfigurationService>().appConfig.vlcConfig.executablePath },
                // The mapping is written by the title card before playback starts; the
                // player only reads it back, and an unmapped file writes no episode.
                episodeResolver = { request ->
                    runCatching { get<EpisodeRepository>().fileMapping(request.torrentHash, request.filePath) }
                        .onFailure {
                            playerLogger.error(it) { "database: cannot resolve episode mapping for playback" }
                        }
                        .getOrNull()?.episodeId
                },
                audio = AudioSelectionPortAdapter(get()),
                titleResolver = { request ->
                    runCatching { get<EpisodeRepository>().fileMapping(request.torrentHash, request.filePath) }
                        .onFailure {
                            playerLogger.error(it) { "database: cannot resolve title mapping for playback" }
                        }
                        .getOrNull()?.episodeId?.let { id -> null }
                },
            ),
        )
    }
}
