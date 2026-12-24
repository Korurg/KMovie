package com.github.korurg.feature.library.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchReleaseService
import org.koin.dsl.module

/** "Add to library": the release, title and TorrServer join shared by the screens. */
fun libraryModule() = module {
    single {
        LibraryAddService(
            torrServer = get(),
            repository = get(),
            // The link between a release and the TMDB title lives here; TorrServer
            // only needs to know how to perform it.
            linkTitle = { title, release -> get<TitleLinksRepository>().linkRelease(title, release) },
        )
    }
    single { LibraryService(get(), get()) { get<ConfigurationService>().appConfig.generalConfig.language } }
    single {
        WatchReleaseService(
            library = get(),
            progress = get(),
            episodes = get(),
            audio = get(),
            playback = get(),
        )
    }
}
