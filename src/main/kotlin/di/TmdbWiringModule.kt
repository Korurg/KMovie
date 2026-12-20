package com.github.korurg.di

import com.github.korurg.feature.tmdb.di.tmdbModule
import org.koin.dsl.module

/** Wires the TMDB integration into the root graph. */
fun tmdbWiringModule() = module {
    includes(tmdbModule())
}
