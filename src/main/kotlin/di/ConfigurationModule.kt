package com.github.korurg.di

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppProfile
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module
import java.nio.file.Path

fun configurationModule(
    profile: AppProfile = AppProfile.MAIN,
    configurationPath: Path = ConfigurationService.defaultConfigPath(profile),
) = module {
    single(createdAtStart = true) {
        ConfigurationService(AppJson.file, configurationPath, profile.defaultConfig())
    }
}
