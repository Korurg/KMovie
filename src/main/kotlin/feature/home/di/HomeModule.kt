package com.github.korurg.feature.home.di

import com.github.korurg.feature.home.ContinueWatchingFeed
import com.github.korurg.feature.home.HomeController
import com.github.korurg.shared.language.LanguageState
import org.koin.dsl.module

/** The home rail reads the watch history of all titles. */
fun homeModule() = module {
    single { ContinueWatchingFeed(get(), get(), get(), { get<LanguageState>().language }) }
    single { HomeController(get(), get(), get(), get(), get()) }
}
