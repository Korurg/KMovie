package com.github.korurg.feature.torrserver.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.Draft
import com.github.korurg.feature.torrserver.domain.ParsedDraft
import com.github.korurg.feature.torrserver.domain.TorrServerSettingsData
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.torrServerRequiresContainerRecreate
import com.github.korurg.feature.torrserver.settings.saveTorrServerConfig
import com.github.korurg.feature.torrserver.settings.toSettingsData
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.TorrServerRequestException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.i18n.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State and actions of the TorrServer settings screen. */
class TorrServerSettingsStateHolder(
    private val configurationService: ConfigurationService,
    private val service: TorrServerService,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(TorrServerSettingsUiState())

    /** Current settings screen state. */
    val state: StateFlow<TorrServerSettingsUiState> = _state.asStateFlow()

    private val savedData: TorrServerSettingsData
        get() = configurationService.appConfig.torrServerConfig.toSettingsData()

    init {
        updateDraft(Draft.from(savedData))
        scope.launch {
            service.state.collect { serverState ->
                _state.update { it.copy(serverState = serverState) }
            }
        }
    }

    /** Changes whether kmovie manages the container; applied immediately. */
    fun onManageContainerChanged(value: Boolean) {
        val saved = saveTorrServerConfig(configurationService, savedData.copy(manageContainer = value))
        if (saved.isFailure) {
            _state.update {
                it.copy(
                    messageKey = MessageKey.CONFIG_SAVE_FAILED,
                    messageDetail = saved.exceptionOrNull()?.message,
                )
            }
            return
        }
        updateDraft(_state.value.draft.copy(manageContainer = value))
        scope.launch {
            runCatchingCancellable { service.ensureRunning() }
                .onFailure { error -> logApplyFailure(error, "torrserver: cannot apply the container setting") }
        }
    }

    /** Updates any editable draft field. */
    fun onDraftChanged(draft: Draft) {
        updateDraft(draft)
    }

    /** Enables seeding immediately; disabling asks for confirmation first. */
    fun onSeedingChanged(value: Boolean) {
        if (value) {
            val saved = saveTorrServerConfig(configurationService, savedData.copy(seedingEnabled = true))
            if (saved.isFailure) {
                _state.update {
                    it.copy(
                        messageKey = MessageKey.CONFIG_SAVE_FAILED,
                        messageDetail = saved.exceptionOrNull()?.message,
                    )
                }
                return
            }
            updateDraft(_state.value.draft.copy(seeding = true))
            applyLive()
        } else {
            _state.update { it.copy(warningOpen = true) }
        }
    }

    /** Confirms disabling seeding. */
    fun onDisableSeeding() {
        _state.update { it.copy(warningOpen = false) }
        val saved = saveTorrServerConfig(configurationService, savedData.copy(seedingEnabled = false))
        if (saved.isFailure) {
            _state.update {
                it.copy(
                    messageKey = MessageKey.CONFIG_SAVE_FAILED,
                    messageDetail = saved.exceptionOrNull()?.message,
                )
            }
            return
        }
        updateDraft(_state.value.draft.copy(seeding = false))
        applyLive()
    }

    /** Closes the seeding warning dialog. */
    fun onWarningDismissed() {
        _state.update { it.copy(warningOpen = false) }
    }

    /** Applies the valid pending settings, recreating the container when needed. */
    fun onApply() {
        val current = _state.value
        if (!current.parsed.allValid) return
        val next = current.parsed.config.takeIf { it != savedData } ?: return
        val previous = savedData
        val saved = saveTorrServerConfig(configurationService, next)
        if (saved.isFailure) {
            _state.update {
                it.copy(
                    messageKey = MessageKey.CONFIG_SAVE_FAILED,
                    messageDetail = saved.exceptionOrNull()?.message,
                )
            }
            return
        }
        updateDraft(_state.value.draft)
        _state.update { it.copy(applying = true) }
        scope.launch {
            try {
                runCatchingCancellable {
                    if (torrServerRequiresContainerRecreate(previous, next)) {
                        applyRestartResult(service.restartContainer())
                    } else {
                        applyLiveResult(service.applyLiveSettings())
                    }
                }.onFailure { error ->
                    logApplyFailure(error, "torrserver: cannot apply the pending settings")
                    _state.update {
                        it.copy(
                            messageKey = MessageKey.TORRSERVER_APPLY_FAILED,
                            messageDetail = error.message,
                        )
                    }
                }
            } finally {
                _state.update { it.copy(applying = false) }
            }
        }
    }

    private fun applyLive() {
        scope.launch { applyLiveResult(service.applyLiveSettings()) }
    }

    private fun applyRestartResult(result: TorrServerState) {
        when (result) {
            is TorrServerState.Failed -> _state.update {
                it.copy(
                    messageKey = MessageKey.of(result.messageKey) ?: MessageKey.TORRSERVER_APPLY_FAILED,
                    messageDetail = result.detail,
                )
            }

            is TorrServerState.Running -> {
                logger.info { "torrserver: container restarted and settings applied" }
                _state.update {
                    it.copy(messageKey = MessageKey.TORRSERVER_APPLIED, messageDetail = null)
                }
            }

            else -> _state.update { it.copy(messageKey = null, messageDetail = null) }
        }
    }

    private fun applyLiveResult(result: Result<Unit>) {
        result
            .onSuccess {
                logger.info { "torrserver: live settings applied" }
                _state.update { current ->
                    current.copy(messageKey = MessageKey.TORRSERVER_LIVE_APPLIED, messageDetail = null)
                }
            }
            .onFailure { error ->
                logApplyFailure(error, "torrserver: cannot apply live settings")
                _state.update {
                    it.copy(messageKey = MessageKey.TORRSERVER_APPLY_FAILED, messageDetail = error.message)
                }
            }
    }

    private fun logApplyFailure(error: Throwable, message: String) {
        if (error is TorrServerUnavailableException || error is TorrServerRequestException) {
            logger.warn(error) { message }
        } else {
            logger.error(error) { message }
        }
    }

    private fun updateDraft(draft: Draft) {
        val saved = savedData
        val parsed = ParsedDraft.of(draft, saved)
        val pending = parsed.config.takeIf { parsed.allValid && it != saved }
        val requiresRecreate = pending?.let { torrServerRequiresContainerRecreate(saved, it) }
        _state.update {
            it.copy(
                draft = draft,
                parsed = parsed,
                pending = pending != null,
                pendingContainer = requiresRecreate == true,
                pendingLive = pending != null && requiresRecreate == false,
                resolvedCachePath = configurationService.paths.resolve(draft.cachePath.trim()),
                resolvedConfigPath = configurationService.paths.resolve(draft.configPath.trim()),
            )
        }
    }
}
