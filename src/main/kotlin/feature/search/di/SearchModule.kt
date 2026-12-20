package com.github.korurg.feature.search.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.di.searchWiringModule
import com.github.korurg.feature.search.SearchPortsService
import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.SearchSourcesService
import com.github.korurg.feature.search.ui.SearchStateHolder
import org.koin.dsl.module

/** Search pipelines and the hoisted screen state. */
fun searchModule() = module {
    includes(searchWiringModule())
    single {
        SearchSourcesService(
            searchService = get(),
            tmdbService = get(),
            tmdbGenreService = get(),
            failureClassifier = get(),
            languageProvider = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single {
        SearchPortsService(
            ranking = get(),
            watchPort = get(),
            audioPort = get(),
            libraryPort = get(),
        )
    }
    single { SearchScreenService(get(), get()) }
    single { SearchStateHolder(get(), get()) }
}
