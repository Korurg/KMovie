package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.LibraryAudioPort
import com.github.korurg.feature.library.domain.LibraryEpisodeFilePort
import com.github.korurg.feature.library.domain.LibraryPlaybackPort
import com.github.korurg.feature.library.domain.WatchReleasePorts
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.torrent.TorrentFile
import org.koin.dsl.module

/** Wires the watch pipeline to episodes, audio and playback across feature boundaries. */
fun libraryWiringModule() = module {
    single<LibraryEpisodeFilePort> {
        val catalog = get<EpisodeCatalogService>()
        object : LibraryEpisodeFilePort {
            override suspend fun startFile(
                titleId: Long,
                torrentHash: String,
                files: List<TorrentFile>,
                continued: EpisodeRef?,
            ) = catalog.startFile(titleId, torrentHash, files, continued)

            override suspend fun startEpisodeFile(
                titleId: Long,
                torrentHash: String,
                files: List<TorrentFile>,
                episode: EpisodeRef,
            ) = catalog.startEpisodeFile(titleId, torrentHash, files, episode)
        }
    }
    single<LibraryAudioPort> {
        val audio = get<AudioService>()
        object : LibraryAudioPort {
            override suspend fun optionsFor(result: SearchResult) = audio.optionsFor(result)

            override suspend fun preferredStudioForTitle(titleId: Long): Long? = audio.preferredForTitle(titleId)?.id

            override suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long? =
                audio.preferredForSeason(titleId, seasonNumber)?.id

            override suspend fun ensureStudio(name: String): Long? = audio.ensureStudio(name)?.id

            override suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long) =
                audio.rememberSeasonChoice(titleId, seasonNumber, studioId)
        }
    }
    single<LibraryPlaybackPort> {
        val playback = get<PlaybackService>()
        object : LibraryPlaybackPort {
            override fun play(request: PlaybackRequest) = playback.play(request)
        }
    }
    single {
        WatchReleaseService(
            library = get(),
            titles = get(),
            progress = get(),
            ports = WatchReleasePorts(
                episodes = get(),
                audio = get(),
                player = get(),
            ),
        )
    }
}
