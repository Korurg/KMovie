package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.collection.CollectionStatusService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.client.PlaybackStatusHooks
import com.github.korurg.feature.playback.domain.AudioSelectionPort
import com.github.korurg.feature.torrserver.TorrServerApiService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
import io.github.oshai.kotlinlogging.KotlinLogging
import org.koin.dsl.module

private val wiringLogger = KotlinLogging.logger {}

/** Wires playback to audio, episodes and TorrServer across feature boundaries. */
fun playbackWiringModule() = module {
    single {
        val configuration = get<ConfigurationService>()
        val episodes = get<EpisodeRepository>()
        val titles = get<TitleRepository>()
        val audio = get<AudioService>()
        val statuses = get<CollectionStatusService>()
        val releases = get<ReleaseTorrentRepository>()
        val links = get<TitleLinksRepository>()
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

                override suspend fun studioForStreamTitle(title: String?): Long? = audio.findStudioForTitle(title)?.id

                override suspend fun rememberStudioForStreamTitle(title: String?): Long? =
                    audio.rememberStreamTitle(title)?.id

                override suspend fun rememberTitleChoice(titleId: Long, studioId: Long) =
                    audio.rememberTitleChoice(titleId, studioId)
            },
            titleResolver = { request ->
                runCatchingCancellable { resolvePlaybackTitleId(episodes, titles, releases, links, request) }
                    .onFailure {
                        wiringLogger.error(it) { "database: cannot resolve title mapping for playback" }
                    }
                    .getOrNull()
            },
            status = PlaybackStatusHooks(
                onStarted = { titleId -> statuses.onPlaybackStarted(titleId) },
                onFinished = { titleId -> statuses.onPlaybackFinished(titleId) },
            ),
        )
    }
    single {
        PlaybackService(
            torrServer = get<TorrServerApiService>(),
            progress = get(),
            scope = get(),
            hooks = get(),
        )
    }
}

private fun resolvePlaybackTitleId(
    episodes: EpisodeRepository,
    titles: TitleRepository,
    releases: ReleaseTorrentRepository,
    links: TitleLinksRepository,
    request: PlaybackRequest,
): Long? {
    val hash = request.torrentHash.lowercase()
    val mapped = episodes.fileMapping(hash, request.filePath)
        ?.let { mapping -> titles.titleIdsOfEpisodes(listOf(mapping.episodeId))[mapping.episodeId] }
    if (mapped != null) return mapped
    val releaseIds = releases.releasesByHashes(listOf(hash))[hash].orEmpty().map { it.id }
    return links.titlesByReleaseIds(releaseIds).values.firstOrNull()?.id
}
