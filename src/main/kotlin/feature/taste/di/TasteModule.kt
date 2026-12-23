package com.github.korurg.feature.taste.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.TasteRepository
import com.github.korurg.feature.taste.TasteSurveyService
import com.github.korurg.feature.taste.ui.TasteSurveyStateHolder
import org.koin.dsl.module

/** Taste survey: repository, service and hoisted home card state. */
fun tasteModule() = module {
    single { TasteRepository(get()) }
    single {
        val configuration = get<ConfigurationService>()
        TasteSurveyService(
            repository = get(),
            language = { configuration.appConfig.generalConfig.language },
        )
    }
    single { TasteSurveyStateHolder(get(), get()) }
}
