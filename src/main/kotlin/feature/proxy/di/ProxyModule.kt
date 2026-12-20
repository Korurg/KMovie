package com.github.korurg.feature.proxy.di

import com.github.korurg.feature.proxy.ProxySettingsService
import com.github.korurg.feature.proxy.ui.ProxySettingsStateHolder
import org.koin.dsl.module

/** The proxy settings scenario and its screen state. */
fun proxyModule() = module {
    single { ProxySettingsService(get(), get(), get(), get()) }
    single { ProxySettingsStateHolder(get(), get()) }
}
