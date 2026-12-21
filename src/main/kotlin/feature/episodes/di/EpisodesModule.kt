package com.github.korurg.feature.episodes.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.EpisodeRepository
import com.github.korurg.feature.episodes.EpisodeCatalogRefreshService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.EpisodeFileService
import com.github.korurg.feature.episodes.SeriesBlockService
import com.github.korurg.feature.episodes.TorrentEpisodeService
import org.koin.dsl.module

/** Episodes of a title: storage, file mapping, series block and catalog names. */
fun episodesModule() = module {
    single { EpisodeRepository(get()) }
    single { EpisodeFileService(get(), get()) }
    single { SeriesBlockService(get(), get()) }
    single { TorrentEpisodeService(get(), get()) }
    single {
        EpisodeCatalogRefreshService(
            episodes = get(),
            tmdb = get(),
            tmdbTitles = get(),
            refreshService = get(),
            scope = get(),
        )
    }
    single {
        EpisodeCatalogService(torrentEpisodes = get(), catalogRefresh = get()) {
            get<ConfigurationService>().appConfig.generalConfig.language
        }
    }
}
