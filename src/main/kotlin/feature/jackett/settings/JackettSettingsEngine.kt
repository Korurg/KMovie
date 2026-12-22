package com.github.korurg.feature.jackett.settings

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettConnections
import com.github.korurg.feature.jackett.ui.JackettSettingsUiState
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

private const val DRAG_COOLDOWN_MS = 180L

/** Behavior behind the Jackett settings state holder: config mapping, persistence and indexer loading. */
internal class JackettSettingsEngine(
    private val configurationService: ConfigurationService,
    private val dockerService: JackettDockerService,
    private val scope: CoroutineScope,
) {
    private val store = JackettSettingsConfigStore(configurationService)
    private val _state = MutableStateFlow(store.initialState())

    /** Current state. */
    val state: StateFlow<JackettSettingsUiState> = _state.asStateFlow()

    private val loader = JackettIndexerLoader(_state, dockerService, scope, store)
    private var connectionDragCooldownUntil = 0L

    init {
        scope.launch {
            dockerService.states.collect { states ->
                _state.update { it.copy(states = states) }
                loader.autoLoadIndexers()
            }
        }
        scope.launch {
            configurationService.config.collect { config ->
                _state.update { current ->
                    current.copy(
                        connections = config.jackettConfig.normalized().ordered.map { it.toUi() },
                        proxyServers = config.proxyConfig.usableServers.map { it.toChoice() },
                    )
                }
                loader.autoLoadIndexers()
            }
        }
    }

    /** Loads indexers for enabled connections when the screen is entered. */
    fun onScreenEntered() {
        loader.autoLoadIndexers()
    }

    /** Adds a remote connection at the end of the priority list. */
    fun onAddRemote() {
        val result = store.persist(JackettConnections.addRemote(_state.value.connections))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    /** Adds a Docker connection at the end of the priority list. */
    fun onAddDocker() {
        val result = store.persist(JackettConnections.addDocker(_state.value.connections))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    /** Moves a connection one priority step up. */
    fun onMoveConnectionUp(connectionId: String) {
        val result = store.persist(JackettConnections.moveUp(_state.value.connections, connectionId))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    /** Moves a connection one priority step down. */
    fun onMoveConnectionDown(connectionId: String) {
        val result = store.persist(JackettConnections.moveDown(_state.value.connections, connectionId))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    /** Persists an edited connection and reacts to settings that affect the container. */
    fun onConnectionChanged(connection: JackettConnectionUi) {
        val previous = _state.value.connections.firstOrNull { it.id == connection.id }
        val result = store.persist(_state.value.connections.map { if (it.id == connection.id) connection else it })
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
        if (result.isFailure) return
        if (JackettConnections.requiresRestart(previous, connection)) {
            dockerService.scheduleRestart(connection.id)
        }
        if (!connection.indexerPriority.enabled && previous?.indexerPriority?.enabled == true) return
        if (loader.shouldLoadAfterReplace(connection)) loader.loadIndexers(connection.id)
    }

    /** Stops the connection's container and removes it from the list. */
    fun onRemoveConnection(connectionId: String) {
        dockerService.stopConnectionInBackground(connectionId)
        val result = store.persist(JackettConnections.remove(_state.value.connections, connectionId))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    /** Checks a connection and publishes the outcome in the shared states flow. */
    fun onCheckConnection(connection: JackettConnectionUi) {
        scope.launch {
            runCatchingCancellable { dockerService.check(connection.toConfig()) }
                .onFailure { error ->
                    if (JackettDockerService.isExpectedFailure(error)) {
                        logger.warn(error) { "jackett: connection check failed for ${connection.id}" }
                    } else {
                        logger.error(error) { "jackett: connection check failed unexpectedly" }
                    }
                }
        }
    }

    /** Reloads the indexer list of one connection. */
    fun onLoadIndexers(connectionId: String) {
        loader.loadIndexers(connectionId)
    }

    /** Marks the connection as dragged, or clears the drag state when [connectionId] is null. */
    fun onConnectionDragChanged(connectionId: String?) {
        _state.update { it.copy(draggedConnectionId = connectionId) }
    }

    /** Moves the dragged connection to the hovered list position. */
    fun onConnectionDragTo(targetIndex: Int) {
        val id = _state.value.draggedConnectionId ?: return
        if (System.currentTimeMillis() < connectionDragCooldownUntil) return
        val connections = _state.value.connections
        if (targetIndex !in connections.indices) return
        val currentIndex = connections.indexOfFirst { it.id == id }
        if (currentIndex < 0 || currentIndex == targetIndex) return
        val result = store.persist(JackettConnections.moveTo(connections, id, targetIndex))
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
        if (result.isSuccess) connectionDragCooldownUntil = System.currentTimeMillis() + DRAG_COOLDOWN_MS
    }
}
