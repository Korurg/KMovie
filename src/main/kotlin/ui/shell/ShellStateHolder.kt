package com.github.korurg.ui.shell

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackAudioPromptEvent
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.update.UpdateService
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.UpdateError
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.feature.update.domain.UpdateState
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.i18n.UiMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEV_VERSION = "dev"
private const val UPDATE_NOTICE_AUTO_HIDE_MILLIS = 30_000L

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

    /** Auto-hide delay; tests shorten it. */
    internal var updateNoticeAutoHideMillis: Long = UPDATE_NOTICE_AUTO_HIDE_MILLIS

    private val updateNotice = UpdateNoticeController(
        updateService = updateService,
        scope = scope,
        autoHideDelayMillis = { updateNoticeAutoHideMillis },
        onNoticeChanged = { notice -> _state.update { it.copy(updateNotice = notice) } },
    )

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
                updateNotice.onUpdateState(updateState)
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
        scope.launch {
            playbackService.pendingAudio.collect { request ->
                _state.update { it.copy(pendingAudio = request) }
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

    /** Starts the update from the notification card; the card then shows progress. */
    fun onUpdateRequested() = updateNotice.onUpdateRequested()

    /** Retries the failed update step from the notification card. */
    fun onUpdateRetryRequested() = updateNotice.onUpdateRetryRequested()

    /** Hides this update version in the notification until the next launch. */
    fun onUpdateNoticeDismissed() = updateNotice.onDismiss()

    /** Pauses the auto-hide timer while the pointer is over the card. */
    fun onUpdateNoticeHoverChanged(hovered: Boolean) = updateNotice.onHoverChanged(hovered)

    /** Handles a user action in the post-start dubbing dialog. */
    fun onAudioPromptEvent(event: PlaybackAudioPromptEvent) {
        playbackService.onAudioPromptEvent(event)
    }

    private fun PlaybackEvent.toMessage(): UiMessage = when (this) {
        PlaybackEvent.PlayerUnavailable -> UiMessage(MessageKey.VLC_NOT_CONFIGURED)
        PlaybackEvent.PlayerStartFailed -> UiMessage(MessageKey.VLC_START_FAILED)
        PlaybackEvent.TorrentWakeFailed -> UiMessage(MessageKey.TORRENT_ADD_FAILED)
        PlaybackEvent.FileMissing -> UiMessage(MessageKey.TORRSERVER_FILE_MISSING)
    }

    private class UpdateNoticeController(
        private val updateService: UpdateService,
        private val scope: CoroutineScope,
        private val autoHideDelayMillis: () -> Long,
        private val onNoticeChanged: (UpdateNoticeUiState?) -> Unit,
    ) {
        private val lock = Any()
        private val hiddenVersions = mutableSetOf<AppVersion>()
        private var autoHideJob: Job? = null
        private var currentUpdate: UpdateState? = null
        private var noticeVersion: AppVersion? = null
        private var hovered = false

        fun onUpdateRequested() {
            synchronized(lock) { cancelAutoHide() }
            updateService.installAvailableUpdate()
        }

        fun onUpdateRetryRequested() {
            synchronized(lock) { cancelAutoHide() }
            updateService.retry()
        }

        fun onDismiss() {
            synchronized(lock) {
                val version = noticeVersion ?: return
                hideVersion(version)
            }
        }

        fun onHoverChanged(value: Boolean) {
            synchronized(lock) {
                hovered = value
                val update = currentUpdate ?: return
                val version = noticeVersion ?: return
                if (update.phase != UpdatePhase.AVAILABLE) return
                if (value) cancelAutoHide() else scheduleAutoHide(version)
            }
        }

        fun onUpdateState(updateState: UpdateState) {
            synchronized(lock) {
                currentUpdate = updateState
                val notice = noticeFor(updateState)
                noticeVersion = if (notice == null) null else updateState.latestVersion
                if (notice == null) hovered = false
                onNoticeChanged(notice)
                if (notice != null && updateState.phase == UpdatePhase.AVAILABLE) {
                    updateState.latestVersion?.let(::scheduleAutoHide)
                } else {
                    cancelAutoHide()
                }
            }
        }

        private fun noticeFor(updateState: UpdateState): UpdateNoticeUiState? {
            val version = updateState.latestVersion ?: return null
            if (version in hiddenVersions) return null
            return when (updateState.phase) {
                UpdatePhase.AVAILABLE -> UpdateNoticeUiState(version = version.toString())

                UpdatePhase.DOWNLOADING -> UpdateNoticeUiState(
                    version = version.toString(),
                    downloading = true,
                    progress = updateState.progress,
                )

                UpdatePhase.FAILED -> updateState.error?.let { error ->
                    UpdateNoticeUiState(
                        version = version.toString(),
                        errorMessageKey = error.toMessageKey(),
                        canRetry = error.retryable,
                    )
                }

                else -> null
            }
        }

        private fun scheduleAutoHide(version: AppVersion) {
            if (hovered) return
            if (autoHideJob?.isActive == true && noticeVersion == version) return
            autoHideJob?.cancel()
            autoHideJob = scope.launch {
                delay(autoHideDelayMillis())
                hideAutoHiddenVersion(version)
            }
        }

        private fun cancelAutoHide() {
            autoHideJob?.cancel()
            autoHideJob = null
        }

        private fun hideAutoHiddenVersion(version: AppVersion) {
            synchronized(lock) {
                val update = currentUpdate ?: return
                if (update.phase != UpdatePhase.AVAILABLE || noticeVersion != version) return
                hideVersion(version)
            }
        }

        private fun hideVersion(version: AppVersion) {
            hiddenVersions += version
            noticeVersion = null
            hovered = false
            cancelAutoHide()
            onNoticeChanged(null)
        }

        private fun UpdateError.toMessageKey(): MessageKey = when (this) {
            UpdateError.CHECK_FAILED -> MessageKey.UPDATE_CHECK_FAILED
            UpdateError.DOWNLOAD_FAILED -> MessageKey.UPDATE_DOWNLOAD_FAILED
            UpdateError.CHECKSUM_MISMATCH -> MessageKey.UPDATE_CHECKSUM_MISMATCH
            UpdateError.INSTALL_FAILED -> MessageKey.UPDATE_INSTALL_FAILED
            UpdateError.NOT_SUPPORTED -> MessageKey.UPDATE_NOT_SUPPORTED
            UpdateError.NOT_WRITABLE -> MessageKey.UPDATE_NOT_WRITABLE
        }
    }
}
