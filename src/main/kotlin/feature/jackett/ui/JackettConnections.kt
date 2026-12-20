package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettProxyChoice
import com.github.korurg.shared.platform.openInBrowser
import com.github.korurg.ui.i18n.localizedText

@Composable
internal fun ConnectionEditor(
    state: JackettSettingsUiState,
    connection: JackettConnectionUi,
    index: Int,
    actions: JackettConnectionActions,
) {
    val shape = RoundedCornerShape(8.dp)
    var indexersExpanded by remember(connection.id) { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(
                if (state.draggedConnectionId == connection.id) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shape,
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .onGloballyPositioned { actions.onBounds(connection.id, it.boundsInRoot()) }
            .padding(12.dp),
    ) {
        ConnectionHeader(state, connection, index, actions)
        ConnectionBody(connection, state.proxyServers, actions)
        SettingBlock(
            title = localizedText("jackettSectionIndexers"),
            expanded = indexersExpanded,
            onToggle = { indexersExpanded = !indexersExpanded },
        ) {
            IndexerPriorityFields(
                connection = connection,
                indexers = state.indexersByConnection[connection.id].orEmpty(),
                loading = connection.id in state.loadingIndexers,
                error = state.indexerErrors[connection.id],
                actions = actions,
            )
        }
        ConnectionFooter(connection, actions)
    }
}

@Composable
private fun ConnectionBody(
    connection: JackettConnectionUi,
    proxyServers: List<JackettProxyChoice>,
    actions: JackettConnectionActions,
) {
    when (connection) {
        is JackettConnectionUi.Remote -> SettingBlock(localizedText("jackettSectionRemote")) {
            RemoteFields(connection) { actions.onChanged(it) }
        }

        is JackettConnectionUi.Docker -> {
            SettingBlock(localizedText("jackettSectionDocker")) {
                DockerFields(connection) { actions.onChanged(it) }
            }
            SettingBlock(localizedText("flaresolverrTitle")) {
                FlareSolverrFields(connection.flareSolverr) { fs ->
                    actions.onChanged(connection.copy(flareSolverr = fs))
                }
            }
            SettingBlock(localizedText("jackettSectionProxy")) {
                ProxyFields(connection, proxyServers) { actions.onChanged(it) }
            }
        }
    }
}

@Composable
private fun ConnectionHeader(
    state: JackettSettingsUiState,
    connection: JackettConnectionUi,
    index: Int,
    actions: JackettConnectionActions,
) {
    val connectionState = state.states[connection.id] ?: JackettConnectionState.Idle
    Row(verticalAlignment = Alignment.Top) {
        DragHandle(
            onDragStart = { actions.onDragStart(connection.id) },
            onDragTo = actions::onDragTo,
            onDragEnd = actions::onDragEnd,
        )
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${index + 1}. ${connection.name.ifBlank { localizedText("jackettConnection") }}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = localizedText(
                        if (connection is JackettConnectionUi.Docker) "jackettDocker" else "jackettRemote",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            StatusRow(
                connectionState,
                Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { actions.onMoveUp(connection.id) },
                enabled = index > 0,
                modifier = Modifier.size(28.dp),
            ) {
                Text("↑", style = MaterialTheme.typography.titleMedium)
            }
            IconButton(
                onClick = { actions.onMoveDown(connection.id) },
                enabled = index < state.connections.lastIndex,
                modifier = Modifier.size(28.dp),
            ) {
                Text("↓", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = { actions.onRemove(connection.id) }) {
                Text(localizedText("jackettRemove"))
            }
        }
    }
}

@Composable
private fun ConnectionFooter(connection: JackettConnectionUi, actions: JackettConnectionActions) {
    Row(
        modifier = Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = { actions.onCheck(connection) }) { Text(localizedText("jackettCheck")) }
        OutlinedButton(onClick = { openInBrowser(connection.webUrl) }) {
            Text(localizedText("jackettOpenInBrowser"))
        }
    }
}
