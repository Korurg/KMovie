package com.github.korurg.feature.title.di

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.episodes.EpisodeFileMapper
import com.github.korurg.feature.episodes.SeriesBlockBuilder
import com.github.korurg.feature.episodes.TorrentEpisodeService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.TmdbTitleMatcher
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.shared.language.LanguageState
import org.koin.dsl.module

/** The title card: its data layer, the match to TMDB and the hoisted card state. */
fun titleModule() = module {
    single { TitleRepository(get()) }
    single { EpisodeRepository(get()) }
    single { EpisodeFileMapper(get(), get()) }
    single { SeriesBlockBuilder(get(), get()) }
    single { TorrentEpisodeService(get(), get()) }
    single { EpisodeCatalog(get(), get(), get(), { get<LanguageState>().language }) }
    single { TmdbTitleMatcher(get(), get(), { get<LanguageState>().language }) }
    single {
        TitleService(
            titles = get(),
            episodes = get(),
            releases = get(),
            progress = get(),
            episodeCatalog = get(),
            tmdb = get(),
            matcher = get(),
            language = { get<LanguageState>().language },
        )
    }
    // Hoisted above the screen switcher, so the card survives navigation.
    single { TitlePageState() }
}
