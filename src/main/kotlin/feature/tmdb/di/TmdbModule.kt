package com.github.korurg.feature.tmdb.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.GenreRepository
import com.github.korurg.database.TmdbPopularRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.tmdb.TmdbCatalogStorageService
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
    single {
        val tmdb = get<TmdbService>()
        TmdbCatalogService(
            storage = get(),
            fetchDetails = { type, id, language -> tmdb.details(type, id, language) },
            isAvailable = { tmdb.available },
            refreshService = get(),
            scope = get(),
        )
    }
    single { TmdbCatalogStorageService(get(), get()) }
    single { TmdbCatalogRefreshService() }
    single { TmdbGenreService(get(), get(), get()) }
    single { TmdbSettingsService(get(), get(), get(), get()) }
    single { TmdbSettingsStateHolder(get(), get()) }
}
