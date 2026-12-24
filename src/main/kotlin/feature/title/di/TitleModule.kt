package com.github.korurg.feature.title.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.TmdbTitleMatcherService
import com.github.korurg.feature.title.screen.TitleReleaseScenarioService
import com.github.korurg.feature.title.screen.TitleScenarioLoadingService
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.title.ui.TitleStateHolder
import org.koin.dsl.module

/** The title card: its stored titles, the match to TMDB and the hoisted screen state. */
fun titleModule() = module {
    single { TitleRepository(get()) }
    single { TitleLinksRepository(get()) }
    single {
        TmdbTitleMatcherService(get(), get()) {
            get<ConfigurationService>().appConfig.generalConfig.language
        }
    }
    single {
        TitleService(
            titles = get(),
            links = get(),
            playbackHistory = get(),
            matcher = get(),
            language = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single {
        TitleScenarioLoadingService(
            titleService = get(),
            episodes = get(),
            tmdbCatalog = get(),
            torrServer = get(),
        )
    }
    single {
        TitleReleaseScenarioService(
            search = get(),
            recommender = get(),
            watchRelease = get(),
            audio = get(),
            torrServer = get(),
        )
    }
    single {
        TitleScreenScenarioService(
            titleService = get(),
            episodes = get(),
            collection = get(),
            playback = get(),
            libraryAdd = get(),
            loading = get(),
        )
    }
    // Hoisted above the screen switcher, so the card survives navigation.
    single { TitleStateHolder(get(), get(), get()) }
}
