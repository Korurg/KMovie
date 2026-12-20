package com.github.korurg.di

import com.github.korurg.shared.coroutines.AppCoroutineScope
import kotlinx.coroutines.CoroutineScope
import org.koin.dsl.module

/** Application-wide coroutine scope owned by the composition root. */
fun coroutineModule() = module {
    single<CoroutineScope> { AppCoroutineScope() }
}
