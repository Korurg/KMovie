package com.github.korurg.feature.collection.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.catalog.CollectionCatalogService
import com.github.korurg.feature.collection.ui.CollectionStateHolder
import org.koin.dsl.module

/** Collection statuses, its one service and the collection screen wiring. */
fun collectionModule() = module {
    single { TitleStatusRepository(get()) }
    single { CollectionRepository(get()) }
    single {
        CollectionService(
            catalog = CollectionCatalogService(
                statuses = get(),
                titles = get(),
                links = get(),
                progress = get(),
                collection = get(),
                history = get(),
            ),
            playback = get(),
            torrServer = get(),
            scope = get(),
            language = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single { CollectionStateHolder(get(), get()) }
}
