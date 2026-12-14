package com.github.korurg.feature.search.di

import com.github.korurg.feature.search.ui.SearchState
import com.github.korurg.feature.title.ui.TmdbState
import org.koin.dsl.module

/** Search keeps its state above the screen switcher, so a query survives navigation. */
fun searchModule() = module {
    single { SearchState() }
    // Suggestion list and the picker's last source belong to the search screen even
    // though the type lives next to the title card.
    single { TmdbState() }
}
