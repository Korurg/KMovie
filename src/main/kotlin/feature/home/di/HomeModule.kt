package com.github.korurg.feature.home.di

import com.github.korurg.feature.home.ContinueWatchingService
import com.github.korurg.feature.home.HomeService
import com.github.korurg.feature.home.ui.HomeStateHolder
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import org.koin.dsl.module

/** The home rails read the watch history of all titles and the TMDB popular cache. */
fun homeModule() = module {
    single { ContinueWatchingService(get(), get(), get(), get(), get()) }
    single {
        HomeService(
            continueWatchingService = get(),
            tmdbService = get(),
            popularService = get(),
            genreService = get(),
            configurationService = get(),
            isUnreachable = { error -> error is TmdbUnreachableException },
        )
    }
    single { HomeStateHolder(get(), get()) }
}
