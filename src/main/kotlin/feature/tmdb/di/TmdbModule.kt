package com.github.korurg.feature.tmdb.di

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.api.TmdbClient
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.shared.language.LanguageState
import org.koin.dsl.module

/** TMDB integration: the client, the popular cache and the genre catalog. */
fun tmdbModule() = module {
    single { TmdbClient(get(), get()) }
    single { TmdbPosterCache(get(), get()) }
    single { GenreRepository(get()) }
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
}
