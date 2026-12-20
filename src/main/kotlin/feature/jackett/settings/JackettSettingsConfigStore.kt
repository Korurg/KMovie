package com.github.korurg.feature.jackett.settings

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.ui.JackettSettingsUiState

/** Persists and maps the Jackett settings of the application configuration. */
internal class JackettSettingsConfigStore(private val configurationService: ConfigurationService) {

    fun initialState(): JackettSettingsUiState {
        val config = configurationService.appConfig
        return JackettSettingsUiState(
            connections = config.jackettConfig.normalized().ordered.map { it.toUi() },
            proxyServers = config.proxyConfig.usableServers.map { it.toChoice() },
        )
    }

    fun persist(next: List<JackettConnectionUi>) {
        val current = configurationService.appConfig
        configurationService.save(
            appConfig = current.copy(
                jackettConfig = current.jackettConfig.normalized().copy(
                    connections = next.map { it.toConfig() },
                ),
            ),
        )
    }
}
