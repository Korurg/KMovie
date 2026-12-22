package com.github.korurg.feature.jackett.settings

import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.mergeIndexerOrder
import com.github.korurg.feature.jackett.domain.withIndexerPriority
import com.github.korurg.feature.jackett.ui.JackettSettingsUiState
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** Loads indexer lists for enabled Jackett connections and merges their priority. */
internal class JackettIndexerLoader(
    private val state: MutableStateFlow<JackettSettingsUiState>,
    private val dockerService: JackettDockerService,
    private val scope: CoroutineScope,
    private val store: JackettSettingsConfigStore,
) {
    fun autoLoadIndexers() {
        val snapshot = state.value
        snapshot.connections.filter { it.indexerPriority.enabled }.forEach { connection ->
            if (shouldAutoLoad(connection, snapshot)) loadIndexers(connection.id)
        }
    }

    fun loadIndexers(connectionId: String) {
        if (connectionId in state.value.loadingIndexers) return
        state.update {
            it.copy(
                loadingIndexers = it.loadingIndexers + connectionId,
                indexerErrors = it.indexerErrors - connectionId,
            )
        }
        scope.launch {
            try {
                val latest = state.value.connections.firstOrNull { it.id == connectionId } ?: return@launch
                runCatchingCancellable { dockerService.loadIndexers(latest.toConfig()) }
                    .onSuccess { list -> onIndexersLoaded(connectionId, list) }
                    .onFailure { error ->
                        if (JackettDockerService.isExpectedFailure(error)) {
                            logger.warn(error) { "jackett: cannot load indexers for $connectionId" }
                        } else {
                            logger.error(error) { "jackett: cannot load indexers for $connectionId" }
                        }
                        state.update {
                            it.copy(indexerErrors = it.indexerErrors + (connectionId to error.message.orEmpty()))
                        }
                    }
            } finally {
                state.update { it.copy(loadingIndexers = it.loadingIndexers - connectionId) }
            }
        }
    }

    fun shouldLoadAfterReplace(connection: JackettConnectionUi): Boolean {
        val snapshot = state.value
        if (!connection.indexerPriority.enabled || connection.indexerPriority.order.isNotEmpty()) return false
        if (connection.id in snapshot.indexerErrors) return false
        return canAutoLoad(connection, snapshot)
    }

    private fun onIndexersLoaded(connectionId: String, list: List<JackettIndexerInfo>) {
        state.update { it.copy(indexersByConnection = it.indexersByConnection + (connectionId to list)) }
        val current = state.value.connections.firstOrNull { it.id == connectionId } ?: return
        val merged = mergeIndexerOrder(current.indexerPriority.order, list.map { it.id })
        if (merged != current.indexerPriority.order) {
            val updated = withIndexerPriority(current, current.indexerPriority.copy(order = merged))
            val result = store.persist(state.value.connections.map { if (it.id == updated.id) updated else it })
            state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
        }
    }

    private fun canAutoLoad(connection: JackettConnectionUi, snapshot: JackettSettingsUiState): Boolean =
        connection !is JackettConnectionUi.Docker ||
            snapshot.states[connection.id] is JackettConnectionState.Running

    private fun shouldAutoLoad(connection: JackettConnectionUi, snapshot: JackettSettingsUiState): Boolean {
        if (!canAutoLoad(connection, snapshot)) return false
        if (connection.id in snapshot.loadingIndexers || connection.id in snapshot.indexerErrors) return false
        return snapshot.indexersByConnection[connection.id] == null
    }
}
