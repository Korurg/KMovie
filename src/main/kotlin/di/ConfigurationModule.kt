package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module
import java.nio.file.Path

fun configurationModule(configurationPath: Path = ConfigurationService.defaultConfigPath()) = module {
    single(createdAtStart = true) {
        ConfigurationService(AppJson.file, configurationPath)
    }
}
