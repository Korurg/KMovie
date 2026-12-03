package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.vlc.VlcLocator
import org.koin.dsl.module

fun playerModule() = module {
    single { WatchProgressRepository(get()) }
    single { VlcLocator() }
    single {
        PlaybackService(
            client = get(),
            progress = get(),
            scope = get(),
            executableProvider = { get<ConfigurationService>().appConfig.vlcConfig.executablePath },
            // The mapping is written by the title card before playback starts; the
            // player only reads it back, and an unmapped file writes no episode.
            episodeResolver = { request ->
                runCatching { get<EpisodeRepository>().fileMapping(request.torrentHash, request.filePath) }
                    .getOrNull()?.episode?.id
            },
            audio = get(),
            titleResolver = { request ->
                runCatching { get<EpisodeRepository>().fileMapping(request.torrentHash, request.filePath) }
                    .getOrNull()?.episode?.title?.id
            },
        )
    }
}
