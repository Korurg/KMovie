package com.github.korurg.di

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.database.TmdbRepository
import com.github.korurg.feature.home.ContinueWatchingFeed
import com.github.korurg.tmdb.TmdbGenreLoader
import com.github.korurg.tmdb.TmdbService
import com.github.korurg.tmdb.api.TmdbClient
import com.github.korurg.tmdb.popular.PopularTmdbService
import com.github.korurg.tmdb.posters.TmdbPosterCache
import com.github.korurg.ui.LanguageState
import com.github.korurg.ui.tmdb.TmdbState
import com.github.korurg.ui.tmdb.TitlePageState
import org.koin.dsl.module

fun tmdbModule() = module {
    single { TmdbClient(get(), get()) }
    single { TmdbPosterCache(get(), get()) }
    single { TmdbRepository(get()) }
    single { TmdbPopularCacheRepository(get()) }
    single { LanguageState() }
    single {
        TmdbService(
            client = get(),
            configuration = get(),
            languageProvider = { get<LanguageState>().language },
        )
    }
    single { PopularTmdbService({ get<TmdbService>().popular(it) }, get(), get()) }
    single { TmdbGenreLoader(get(), get(), get(), get()) }
    single { ContinueWatchingFeed(get(), get(), get(), { get<LanguageState>().language }) }
    single { EpisodeRepository(get()) }
    single { TorrentEpisodeService(get(), get()) }
    single {
        TitleService(
            titles = get(),
            episodes = get(),
            releases = get(),
            progress = get(),
            torrentEpisodes = get(),
            tmdb = get(),
            language = { get<LanguageState>().language },
        )
    }
    single { TitlePageState() }
    // Hoisted like the search state: popular lists and the open title survive
    // switching to Settings and back.
    single { TmdbState() }
}
