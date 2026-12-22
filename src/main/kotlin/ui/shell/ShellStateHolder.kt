package com.github.korurg.ui.shell

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.i18n.UiMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEV_VERSION = "dev"

/** Global UI state and navigation of the window shell. */
class ShellStateHolder(
    private val configurationService: ConfigurationService,
    private val torrServerService: TorrServerService,
    private val playbackService: PlaybackService,
    private val updateService: UpdateService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(
        ShellUiState(
            language = configurationService.appConfig.generalConfig.language,
            currentVersion = updateService.state.value.currentVersion?.toString() ?: DEV_VERSION,
            restartPending = updateService.state.value.phase == UpdatePhase.RESTART_PENDING,
        ),
    )

    /** Current shell state. */
    val state: StateFlow<ShellUiState> = _state.asStateFlow()

    init {
        scope.launch {
            configurationService.config.collect { config ->
                _state.update { it.copy(language = config.generalConfig.language) }
            }
        }
        scope.launch {
            torrServerService.state.collect { serverState ->
                _state.update { it.copy(torrServerRunning = serverState is TorrServerState.Running) }
            }
        }
        scope.launch {
            updateService.state.collect { updateState ->
                _state.update {
                    it.copy(
                        currentVersion = updateState.currentVersion?.toString() ?: DEV_VERSION,
                        restartPending = updateState.phase == UpdatePhase.RESTART_PENDING,
                    )
                }
            }
        }
        scope.launch {
            playbackService.events.collect { event ->
                if (event != null) {
                    val message = event.toMessage()
                    _state.update { it.copy(notices = it.notices + message) }
                    playbackService.consumeEvent()
                }
            }
        }
    }

    /** Switches the active screen by side panel key and closes any open title card. */
    fun onNavigate(panelKey: String) {
        val screen = Screen.entries.firstOrNull { it.panelKey == panelKey } ?: return
        _state.update { it.copy(currentScreen = screen, titleTarget = null, titleOrigin = null) }
    }

    /** Opens the title card over the current screen. */
    fun onTitleRequested(target: TitleOpenTarget) {
        _state.update { it.copy(titleTarget = target, titleOrigin = it.currentScreen) }
    }

    /** Closes the title card. */
    fun onTitleClosed() {
        _state.update { it.copy(titleTarget = null, titleOrigin = null) }
    }

    /** Selects a settings page. */
    fun onSettingsMenuSelected(menu: ActiveSettingsMenu) {
        _state.update { it.copy(activeSettingsMenu = menu) }
    }

    /** Removes the oldest pending notice. */
    fun onNoticeDismissed() {
        _state.update { it.copy(notices = it.notices.drop(1)) }
    }

    private fun PlaybackEvent.toMessage(): UiMessage = when (this) {
        PlaybackEvent.PlayerUnavailable -> UiMessage(MessageKey.VLC_NOT_CONFIGURED)
        PlaybackEvent.PlayerStartFailed -> UiMessage(MessageKey.VLC_START_FAILED)
        PlaybackEvent.TorrentWakeFailed -> UiMessage(MessageKey.TORRENT_ADD_FAILED)
        PlaybackEvent.FileMissing -> UiMessage(MessageKey.TORRSERVER_FILE_MISSING)
    }
}
