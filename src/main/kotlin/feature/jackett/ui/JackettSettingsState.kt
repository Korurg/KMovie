package com.github.korurg.feature.jackett.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.isExpectedJackettFailure
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** Hoisted state and actions of the Jackett settings screen. */
class JackettSettingsState(
    private val configurationService: ConfigurationService,
    private val dockerService: JackettDockerService,
    private val scope: CoroutineScope,
) {
    /** Connections. */
    var connections by mutableStateOf(configurationService.appConfig.jackettConfig.normalized().ordered)

    /** Proxy servers. */
    val proxyServers = configurationService.appConfig.proxyConfig.usableServers

    /** Add menu open. */
    var addMenuOpen by mutableStateOf(false)

    /** States. */
    var states: Map<String, JackettConnectionState> = emptyMap()

    /** Indexers by connection. */
    var indexersByConnection by mutableStateOf<Map<String, List<JackettIndexerInfo>>>(emptyMap())

    /** Loading indexers. */
    var loadingIndexers by mutableStateOf<Set<String>>(emptySet())

    /** Indexer errors. */
    var indexerErrors by mutableStateOf<Map<String, String>>(emptyMap())

    /** Connection bounds. */
    val connectionBounds = mutableStateMapOf<String, Rect>()

    /** Dragged connection ID. */
    var draggedConnectionId by mutableStateOf<String?>(null)

    /** Connection drag cooldown until. */
    var connectionDragCooldownUntil by mutableStateOf(0L)

    fun persist(next: List<JackettConnection>) {
        connections = next
        val current = configurationService.appConfig
        configurationService.save(
            appConfig = current.copy(
                jackettConfig = JackettConnections.update(current.jackettConfig.normalized(), next),
            ),
        )
    }

    fun loadIndexers(connectionId: String) {
        if (connectionId in loadingIndexers) return
        loadingIndexers = loadingIndexers + connectionId
        indexerErrors = indexerErrors - connectionId
        scope.launch {
            try {
                val latest = connections.firstOrNull { it.id == connectionId } ?: return@launch
                runCatchingCancellable { dockerService.loadIndexers(latest) }
                    .onSuccess { list -> onIndexersLoaded(connectionId, list) }
                    .onFailure { error ->
                        if (error.isExpectedJackettFailure()) {
                            logger.warn(error) { "jackett: cannot load indexers for $connectionId" }
                        } else {
                            logger.error(error) { "jackett: cannot load indexers for $connectionId" }
                        }
                        indexerErrors = indexerErrors + (connectionId to error.message.orEmpty())
                    }
            } finally {
                loadingIndexers = loadingIndexers - connectionId
            }
        }
    }

    private fun onIndexersLoaded(connectionId: String, list: List<JackettIndexerInfo>) {
        indexersByConnection = indexersByConnection + (connectionId to list)
        val current = connections.firstOrNull { it.id == connectionId } ?: return
        val merged = JackettConnections.mergeIndexerOrder(current.indexerPriority.order, list.map { it.id })
        if (merged != current.indexerPriority.order) {
            val updated = JackettConnections.withIndexerPriority(
                current,
                current.indexerPriority.copy(order = merged),
            )
            persist(connections.map { if (it.id == updated.id) updated else it })
        }
    }

    fun replace(connection: JackettConnection) {
        val previous = connections.firstOrNull { it.id == connection.id }
        persist(connections.map { if (it.id == connection.id) connection else it })
        if (JackettConnections.requiresRestart(previous, connection)) {
            dockerService.scheduleRestart(connection.id)
        }
        if (!connection.indexerPriority.enabled && previous?.indexerPriority?.enabled == true) return
        if (shouldLoadAfterReplace(connection)) loadIndexers(connection.id)
    }

    fun dragConnectionTo(rootY: Float) {
        val id = draggedConnectionId ?: return
        if (System.currentTimeMillis() < connectionDragCooldownUntil) return
        val targetIndex = connections.indexOfFirst { item ->
            val bounds = connectionBounds[item.id] ?: return@indexOfFirst false
            rootY >= bounds.top && rootY <= bounds.bottom
        }
        if (targetIndex < 0) return
        val currentIndex = connections.indexOfFirst { it.id == id }
        if (currentIndex < 0 || currentIndex == targetIndex) return
        persist(JackettConnections.moveTo(connections, id, targetIndex))
        connectionDragCooldownUntil = System.currentTimeMillis() + DRAG_COOLDOWN_MS
    }

    fun autoLoadIndexers() {
        connections.filter { it.indexerPriority.enabled }.forEach { connection ->
            if (shouldAutoLoad(connection)) loadIndexers(connection.id)
        }
    }

    fun removeConnection(connection: JackettConnection) {
        dockerService.stopConnectionInBackground(connection.id)
        persist(JackettConnections.remove(connections, connection.id))
    }

    fun checkConnection(connection: JackettConnection) {
        scope.launch {
            runCatchingCancellable { dockerService.check(connection) }
                .onFailure { error ->
                    if (error.isExpectedJackettFailure()) {
                        logger.warn(error) { "jackett: connection check failed for ${connection.id}" }
                    } else {
                        logger.error(error) { "jackett: connection check failed unexpectedly" }
                    }
                }
        }
    }

    private fun canAutoLoad(connection: JackettConnection): Boolean =
        connection !is DockerJackettConnection || states[connection.id] is JackettConnectionState.Running

    private fun shouldLoadAfterReplace(connection: JackettConnection): Boolean {
        if (!connection.indexerPriority.enabled || connection.indexerPriority.order.isNotEmpty()) return false
        if (connection.id in indexerErrors) return false
        return canAutoLoad(connection)
    }

    private fun shouldAutoLoad(connection: JackettConnection): Boolean {
        if (!canAutoLoad(connection)) return false
        if (connection.id in loadingIndexers || connection.id in indexerErrors) return false
        return indexersByConnection[connection.id] == null
    }

    private companion object {
        const val DRAG_COOLDOWN_MS = 180L
    }
}
