package com.github.korurg.feature.update.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEV_VERSION = "dev"

/** State holder of the updates settings screen. */
class UpdatesSettingsStateHolder(
    private val updateService: UpdateService,
    private val configurationService: ConfigurationService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(initialState())

    /** Current updates settings state. */
    val state: StateFlow<UpdatesSettingsUiState> = _state.asStateFlow()

    init {
        scope.launch {
            updateService.state.collect { updateState ->
                _state.update { current -> updateState.toUiState(current.checkOnStartup) }
            }
        }
    }

    fun onCheckForUpdates() = updateService.checkForUpdates()

    fun onUpdate() = updateService.installAvailableUpdate()

    fun onRetry() = updateService.retry()

    /** Saves the startup check preference for later launches. */
    fun onCheckOnStartupChanged(enabled: Boolean) {
        val result = configurationService.updateSection { current ->
            current.copy(updateConfig = current.updateConfig.copy(checkOnStartup = enabled))
        }
        if (result.isSuccess) {
            _state.update { it.copy(checkOnStartup = enabled) }
        }
    }

    private fun initialState(): UpdatesSettingsUiState {
        val config = configurationService.appConfig
        return updateService.state.value.toUiState(config.updateConfig.checkOnStartup)
    }
}

private fun UpdateState.toUiState(checkOnStartup: Boolean): UpdatesSettingsUiState = UpdatesSettingsUiState(
    currentVersion = currentVersion?.toString() ?: DEV_VERSION,
    checkOnStartup = checkOnStartup,
    phase = phase,
    latestVersion = latestVersion?.toString(),
    downloadedPath = downloadedJar?.toString(),
    progress = progress,
    errorMessageKey = error?.takeIf { phase == UpdatePhase.FAILED }?.toMessageKey(),
    canRetry = phase == UpdatePhase.FAILED && error?.retryable == true,
)

private fun UpdateError.toMessageKey(): MessageKey = when (this) {
    UpdateError.CHECK_FAILED -> MessageKey.UPDATE_CHECK_FAILED
    UpdateError.DOWNLOAD_FAILED -> MessageKey.UPDATE_DOWNLOAD_FAILED
    UpdateError.CHECKSUM_MISMATCH -> MessageKey.UPDATE_CHECKSUM_MISMATCH
    UpdateError.INSTALL_FAILED -> MessageKey.UPDATE_INSTALL_FAILED
    UpdateError.NOT_SUPPORTED -> MessageKey.UPDATE_NOT_SUPPORTED
    UpdateError.NOT_WRITABLE -> MessageKey.UPDATE_NOT_WRITABLE
}
