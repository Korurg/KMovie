package com.github.korurg.feature.settings.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.feature.settings.domain.LogLevelOption
import com.github.korurg.logging.LoggingService
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private val logger = KotlinLogging.logger {}

/** State holder of the general settings screen. */
class GeneralSettingsStateHolder(
    private val configurationService: ConfigurationService,
    private val loggingService: LoggingService,
) {
    private val _state = MutableStateFlow(initialState())

    /** Current state. */
    val state: StateFlow<GeneralSettingsUiState> = _state.asStateFlow()

    private fun initialState(): GeneralSettingsUiState {
        val config = configurationService.appConfig
        val root = config.paths.root
        return GeneralSettingsUiState(
            language = config.generalConfig.language,
            root = root,
            savedRoot = root,
            resolvedRoot = AppPaths(root.trim()).rootPath().toString(),
            rootValid = AppPaths.isAbsolute(root.trim()),
            rootPending = false,
            logLevel = config.generalConfig.logLevel.toOption(),
        )
    }

    /** Updates the draft root. */
    fun onRootChanged(root: String) {
        _state.update { current ->
            val trimmed = root.trim()
            val valid = AppPaths.isAbsolute(trimmed)
            current.copy(
                root = root,
                rootValid = valid,
                resolvedRoot = if (valid) AppPaths(trimmed).rootPath().toString() else current.resolvedRoot,
                rootPending = valid && trimmed != current.savedRoot,
            )
        }
    }

    /** Persists the draft root. */
    fun onRootApplied() {
        val current = _state.value
        val trimmed = current.root.trim()
        if (!AppPaths.isAbsolute(trimmed) || trimmed == current.savedRoot) return
        val result = configurationService.updateSection { current ->
            current.copy(paths = current.paths.copy(root = trimmed))
        }
        if (result.isSuccess) {
            _state.update {
                it.copy(savedRoot = trimmed, rootPending = false)
            }
        }
    }

    /** Changes and applies the log level. */
    fun onLogLevelSelected(level: LogLevelOption) {
        val next = level.toConfig()
        val result = configurationService.updateSection { current ->
            current.copy(generalConfig = current.generalConfig.copy(logLevel = next))
        }
        if (result.isSuccess) {
            loggingService.setLevel(next)
            logger.info { "logging: level changed to ${next.name}" }
            _state.update { it.copy(logLevel = level) }
        }
    }

    /** Saves the UI language into the configuration. */
    fun onLanguageChanged(language: Language) {
        val result = configurationService.updateSection { current ->
            current.copy(generalConfig = current.generalConfig.copy(language = language))
        }
        if (result.isSuccess) {
            _state.update { it.copy(language = language) }
        }
    }

    private fun LogLevel.toOption(): LogLevelOption = when (this) {
        LogLevel.DEBUG -> LogLevelOption.DEBUG
        LogLevel.INFO -> LogLevelOption.INFO
        LogLevel.WARN -> LogLevelOption.WARN
        LogLevel.ERROR -> LogLevelOption.ERROR
    }

    private fun LogLevelOption.toConfig(): LogLevel = when (this) {
        LogLevelOption.DEBUG -> LogLevel.DEBUG
        LogLevelOption.INFO -> LogLevel.INFO
        LogLevelOption.WARN -> LogLevel.WARN
        LogLevelOption.ERROR -> LogLevel.ERROR
    }
}
