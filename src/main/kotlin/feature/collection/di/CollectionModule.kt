package com.github.korurg.feature.collection.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.feature.collection.CollectionBackfillService
import com.github.korurg.feature.collection.CollectionHistoryService
import com.github.korurg.feature.collection.CollectionItemService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.CollectionStatusService
import com.github.korurg.feature.collection.ui.CollectionStateHolder
import org.koin.dsl.module

/** Collection statuses, the read services and collection screen wiring. */
fun collectionModule() = module {
    single { TitleStatusRepository(get()) }
    single { CollectionRepository(get()) }
    single { CollectionStatusService(get(), get(), get(), get(), get()) }
    single { CollectionHistoryService(get(), get(), get(), get()) }
    single { CollectionBackfillService(get(), get(), get()) }
    single {
        CollectionItemService(
            titles = get(),
            links = get(),
            collection = get(),
            language = { get<ConfigurationService>().appConfig.generalConfig.language },
        )
    }
    single { CollectionService(get(), get(), get()) }
    single { CollectionStateHolder(get(), get(), get()) }
}
