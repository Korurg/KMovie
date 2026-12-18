package com.github.korurg.feature.tmdb.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbPopularCacheRepository
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.api.TmdbClient
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.shared.language.LanguageState
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module

/** TMDB integration: the client, the popular cache and the genre catalog. */
fun tmdbModule() = module {
    single { TmdbClient(get(), AppJson.network) }
    single { TmdbPosterCache(get(), get()) }
    single { GenreRepository(get()) }
    single { TmdbPopularCacheRepository(get()) }
    single { LanguageState(get<ConfigurationService>().appConfig.generalConfig.language) }
    single {
        TmdbService(
            client = get(),
            configuration = get(),
            languageProvider = { get<LanguageState>().language },
        )
    }
    single {
        PopularTmdbService(
            fetchPopular = { media, language -> get<TmdbService>().popular(media, language = language) },
            repository = get(),
            json = AppJson.cache,
        )
    }
    single { TmdbGenreLoader(get(), get(), get()) }
}
