package com.github.korurg.di

import com.github.korurg.ui.shell.ShellStateHolder
import org.koin.dsl.module

/** Global shell state and navigation. */
fun shellModule() = module {
    single { ShellStateHolder(get(), get(), get(), get(), get()) }
}
