package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.logging.LoggingService
import org.koin.dsl.module

/** Application logging, configured before the rest of the graph is created. */
fun loggingModule(
    loggingService: LoggingService = LoggingService(
        LoggingService.logsDirFor(ConfigurationService.defaultConfigPath()),
    ),
) = module {
    single { loggingService }
}
