package com.github.korurg.di

import com.github.korurg.feature.proxy.di.proxyModule
import org.koin.dsl.module

/** Wires the proxy integration and its settings screen into the root graph. */
fun proxyWiringModule() = module {
    includes(proxyModule())
}
