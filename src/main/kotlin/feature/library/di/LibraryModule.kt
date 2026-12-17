package com.github.korurg.feature.library.di

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.linkRelease
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.LibraryService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.library.WatchReleaseServices
import com.github.korurg.shared.language.LanguageState
import org.koin.dsl.module

/** "Add to library" and "watch this release": one pipeline shared by both screens. */
fun libraryModule() = module {
    single {
        LibraryAddService(
            client = get(),
            repository = get(),
            // The link between a release and the TMDB title lives here; TorrServer
            // only needs to know how to perform it.
            linkTitle = { title, release -> get<TitleRepository>().linkRelease(title, release) },
        )
    }
    single { LibraryService(get(), get()) { get<LanguageState>().language } }
    single { WatchRelease(WatchReleaseServices(get(), get(), get(), get(), get(), get())) }
}
