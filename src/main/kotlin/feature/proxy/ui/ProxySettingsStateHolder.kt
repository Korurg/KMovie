package com.github.korurg.feature.proxy.ui

import com.github.korurg.feature.proxy.ProxySettingsService
import com.github.korurg.feature.proxy.domain.ProxyModeOption
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.feature.proxy.domain.ProxySettingsSnapshot
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State holder of the proxy settings screen. */
class ProxySettingsStateHolder(private val service: ProxySettingsService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(service.initial().toUiState())

    /** Current state. */
    val state: StateFlow<ProxySettingsUiState> = _state.asStateFlow()

    /** Re-checks the address availability each time the screen opens. */
    fun onScreenEntered() {
        checkAll()
    }

    /** Selects and persists the routing mode. */
    fun onModeSelected(mode: ProxyModeOption) {
        val result = service.updateMode(mode)
        _state.update { it.copy(mode = mode).withSaveResult(result) }
    }

    /** Saves an edited server entry; disabling or enabling it clears the learned routes. */
    fun onServerChanged(index: Int, server: ProxyServerUi) {
        if (index !in _state.value.servers.indices) return
        val result = service.updateServer(index, server)
        if (result.isFailure) {
            _state.update { it.copy(messageKey = MessageKey.CONFIG_SAVE_FAILED) }
            return
        }
        _state.update { current ->
            current.copy(
                servers = current.servers.toMutableList().also { it[index] = server },
                learned = service.initial().learned,
                messageKey = null,
            )
        }
    }

    /** Removes a server entry and forgets the routes learned against it. */
    fun onServerRemoved(index: Int) {
        if (index !in _state.value.servers.indices) return
        val result = service.removeServer(index)
        if (result.isFailure) {
            _state.update { it.copy(messageKey = MessageKey.CONFIG_SAVE_FAILED) }
            return
        }
        val removedId = _state.value.servers[index].id
        _state.update { current ->
            current.copy(
                servers = current.servers.filterIndexed { position, _ -> position != index },
                checks = current.checks - removedId,
                learned = service.initial().learned,
                messageKey = null,
            )
        }
    }

    /** Adds a new empty server entry and forgets the old learned routes. */
    fun onAddServer() {
        val server = service.addServer().getOrNull()
        if (server == null) {
            _state.update { it.copy(messageKey = MessageKey.CONFIG_SAVE_FAILED) }
            return
        }
        _state.update { current ->
            current.copy(
                servers = current.servers + server,
                learned = service.initial().learned,
                messageKey = null,
            )
        }
    }

    /** Saves the exclusion list draft. */
    fun onExclusionsChanged(value: String) {
        val result = service.updateExclusions(value)
        _state.update { it.copy(exclusions = value).withSaveResult(result) }
    }

    /** Runs a ping check for the server entry. */
    fun onPing(server: ProxyServerUi) {
        _state.updateCheck(server.id) { it.copy(busy = true) }
        scope.launch {
            try {
                runCatchingCancellable { service.ping(server) }
                    .onSuccess { result -> _state.updateCheck(server.id) { it.copy(ping = result) } }
                    .onFailure { logger.error(it) { "proxy: ping check failed unexpectedly" } }
            } finally {
                _state.updateCheck(server.id) { it.copy(busy = false) }
            }
        }
    }

    /** Runs a speed check through the server entry. */
    fun onSpeed(server: ProxyServerUi) {
        _state.updateCheck(server.id) { it.copy(busy = true) }
        scope.launch {
            try {
                runCatchingCancellable { service.speed(server) }
                    .onSuccess { result -> _state.updateCheck(server.id) { it.copy(speed = result) } }
                    .onFailure { logger.error(it) { "proxy: speed check failed unexpectedly" } }
            } finally {
                _state.updateCheck(server.id) { it.copy(busy = false) }
            }
        }
    }

    /** Runs every availability check again. */
    fun onCheckAll() {
        checkAll()
    }

    /** Forgets what was learned for the current addresses. */
    fun onForgetLearned() {
        val learned = service.forgetLearned()
        _state.update { it.copy(learned = learned) }
    }

    private fun checkAll() {
        if (_state.value.checking) return
        _state.update { it.copy(checking = true) }
        scope.launch {
            try {
                runCatchingCancellable { service.checkAll() }
                    .onSuccess { rows -> _state.update { it.copy(availability = rows) } }
                    .onFailure { logger.error(it) { "proxy: availability check failed unexpectedly" } }
                _state.update { it.copy(checkedOnce = true) }
            } finally {
                _state.update { it.copy(checking = false) }
            }
        }
    }
}

private fun MutableStateFlow<ProxySettingsUiState>.updateCheck(
    id: String,
    transform: (ProxyServerCheckUiState) -> ProxyServerCheckUiState,
) {
    update { current ->
        val existing = current.checks[id] ?: ProxyServerCheckUiState()
        current.copy(checks = current.checks + (id to transform(existing)))
    }
}

private fun ProxySettingsSnapshot.toUiState(): ProxySettingsUiState = ProxySettingsUiState(
    mode = mode,
    servers = servers,
    exclusions = exclusions,
    learned = learned,
)

private fun ProxySettingsUiState.withSaveResult(result: Result<Unit>): ProxySettingsUiState =
    copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null)
