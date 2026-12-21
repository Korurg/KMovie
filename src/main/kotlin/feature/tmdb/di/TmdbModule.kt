package com.github.korurg.feature.tmdb.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbPopularRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.feature.tmdb.TmdbGenreService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.TmdbSettingsService
import com.github.korurg.feature.tmdb.client.TmdbClient
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.feature.tmdb.ui.TmdbSettingsStateHolder
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module

/** TMDB integration: the client, the popular cache, the genre catalog and the settings screen. */
fun tmdbModule() = module {
    single { TmdbClient(get(), AppJson.network) }
    single { TmdbPosterCache(get(), get()) }
    single { GenreRepository(get()) }
    single { TmdbTitleRepository(get()) }
    single { TmdbPopularRepository(get()) }
    single {
        TmdbService(
            client = get(),
            configuration = get(),
            languageProvider = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single {
        PopularTmdbService(
            fetchPopular = { media, language -> get<TmdbService>().popular(media, language = language) },
            titleRepository = get(),
            popularRepository = get(),
        )
    }
    single { TmdbGenreService(get(), get(), get()) }
    single { TmdbSettingsService(get(), get(), get(), get()) }
    single { TmdbSettingsStateHolder(get(), get()) }
}
