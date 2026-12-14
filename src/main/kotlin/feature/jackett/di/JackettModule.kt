package com.github.korurg.feature.jackett.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.jackett.JackettNativeClient
import com.github.korurg.feature.jackett.SearchService
import org.koin.dsl.module

fun jackettModule() = module {
    single {
        JackettNativeClient(get(), get())
    }
    single { SearchService(get<ConfigurationService>(), get<JackettNativeClient>()) }
}
