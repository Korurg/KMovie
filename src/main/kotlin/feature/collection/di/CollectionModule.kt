package com.github.korurg.feature.collection.di

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.feature.collection.CollectionStatusService
import org.koin.dsl.module

/** Collection statuses: stored marks, playback transitions and collection screen wiring. */
fun collectionModule() = module {
    single { TitleStatusRepository(get()) }
    single { CollectionRepository(get()) }
    single { CollectionStatusService(get(), get(), get(), get(), get()) }
}
