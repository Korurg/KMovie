package com.github.korurg.feature.search.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.SearchSourcesService
import com.github.korurg.feature.search.ui.SearchStateHolder
import org.koin.dsl.module

/** Search pipelines and the hoisted screen state. */
fun searchModule() = module {
    single {
        SearchSourcesService(
            searchService = get(),
            tmdbService = get(),
            tmdbGenreService = get(),
            languageProvider = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single {
        SearchScreenService(
            sources = get(),
            watchRelease = get(),
            audio = get(),
            libraryAdd = get(),
            recommender = get(),
        )
    }
    single { SearchStateHolder(get(), get()) }
}
