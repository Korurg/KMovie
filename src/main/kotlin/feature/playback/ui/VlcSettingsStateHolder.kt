package com.github.korurg.feature.playback.ui

import com.github.korurg.feature.playback.VlcSettingsService
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** State holder of the VLC settings screen. */
class VlcSettingsStateHolder(private val service: VlcSettingsService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(VlcSettingsUiState(path = service.executablePath()))

    /** Current state. */
    val state: StateFlow<VlcSettingsUiState> = _state.asStateFlow()

    /** Saves a changed path and clears the previous detection message. */
    fun onPathChanged(path: String) {
        val result = service.saveExecutablePath(path)
        _state.update {
            it.copy(
                path = path,
                messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null,
                messageDetail = result.exceptionOrNull()?.message,
            )
        }
    }

    /** Probes the platform for a VLC executable and saves it when found. */
    fun onDetect() {
        if (_state.value.detecting) return
        _state.update { it.copy(detecting = true, messageKey = null, messageDetail = null) }
        scope.launch {
            try {
                val found = service.detect()
                if (found != null) {
                    val saved = service.saveExecutablePath(found)
                    if (saved.isSuccess) {
                        _state.update {
                            it.copy(path = found, messageKey = MessageKey.VLC_PATH_DETECTED, messageDetail = null)
                        }
                    } else {
                        _state.update {
                            it.copy(
                                messageKey = MessageKey.CONFIG_SAVE_FAILED,
                                messageDetail = saved.exceptionOrNull()?.message,
                            )
                        }
                    }
                } else {
                    _state.update { it.copy(messageKey = MessageKey.VLC_PATH_NOT_FOUND, messageDetail = null) }
                }
            } finally {
                _state.update { it.copy(detecting = false) }
            }
        }
    }
}
