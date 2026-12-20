package com.github.korurg.di

import com.github.korurg.feature.speedtest.di.speedTestModule
import org.koin.dsl.module

/** Wires the speed test service into the root graph. */
fun speedTestWiringModule() = module {
    includes(speedTestModule())
}
