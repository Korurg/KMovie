package com.github.korurg.feature.torrents.di

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.feature.torrents.TorrentsDependenciesService
import com.github.korurg.feature.torrents.TorrentsService
import com.github.korurg.feature.torrents.ui.TorrentsStateHolder
import org.koin.dsl.module

/** Torrents screen: polling service, repository access and hoisted screen state. */
fun torrentsModule() = module {
    single { ReleaseTorrentRepository(get()) }
    single {
        TorrentsService(
            dependencies = TorrentsDependenciesService(
                torrServer = get(),
                releases = get(),
                progress = get(),
                libraryAdd = get(),
                playback = get(),
                scope = get(),
            ),
        )
    }
    single { TorrentsStateHolder(service = get(), scope = get()) }
}
