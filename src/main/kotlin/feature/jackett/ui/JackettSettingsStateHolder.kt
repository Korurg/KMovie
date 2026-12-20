package com.github.korurg.feature.jackett.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.settings.JackettSettingsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** State holder of the Jackett settings screen. */
class JackettSettingsStateHolder(
    configurationService: ConfigurationService,
    dockerService: JackettDockerService,
    scope: CoroutineScope,
) {
    private val engine = JackettSettingsEngine(configurationService, dockerService, scope)

    /** Current state. */
    val state: StateFlow<JackettSettingsUiState> = engine.state

    /** Loads indexers for enabled connections when the screen is entered. */
    fun onScreenEntered() = engine.onScreenEntered()

    /** Adds a remote connection at the end of the priority list. */
    fun onAddRemote() = engine.onAddRemote()

    /** Adds a Docker connection at the end of the priority list. */
    fun onAddDocker() = engine.onAddDocker()

    /** Moves a connection one priority step up. */
    fun onMoveConnectionUp(connectionId: String) = engine.onMoveConnectionUp(connectionId)

    /** Moves a connection one priority step down. */
    fun onMoveConnectionDown(connectionId: String) = engine.onMoveConnectionDown(connectionId)

    /** Persists an edited connection and reacts to settings that affect the container. */
    fun onConnectionChanged(connection: JackettConnectionUi) = engine.onConnectionChanged(connection)

    /** Stops the connection's container and removes it from the list. */
    fun onRemoveConnection(connectionId: String) = engine.onRemoveConnection(connectionId)

    /** Checks a connection and publishes the outcome in the shared states flow. */
    fun onCheckConnection(connection: JackettConnectionUi) = engine.onCheckConnection(connection)

    /** Reloads the indexer list of one connection. */
    fun onLoadIndexers(connectionId: String) = engine.onLoadIndexers(connectionId)

    /** Marks the connection as dragged, or clears the drag state when [connectionId] is null. */
    fun onConnectionDragChanged(connectionId: String?) = engine.onConnectionDragChanged(connectionId)

    /** Moves the dragged connection to the hovered list position. */
    fun onConnectionDragTo(targetIndex: Int) = engine.onConnectionDragTo(targetIndex)
}
