package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.ui.localizedText
import org.koin.compose.koinInject

@Composable
fun JackettSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    dockerService: JackettDockerService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val states by dockerService.states.collectAsState()
    val editor = remember(configurationService, dockerService, scope) {
        JackettSettingsState(configurationService, dockerService, scope)
    }
    editor.states = states
    LaunchedEffect(editor.connections, states) {
        editor.autoLoadIndexers()
    }
    SettingsPage(
        title = localizedText("jackettSettings"),
        description = localizedText("jackettSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("jackettConnections")) {
            Text(
                text = localizedText("jackettPriorityHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            editor.connections.forEachIndexed { index, connection ->
                if (index > 0) SettingsDivider()
                ConnectionEditor(editor, index, connection)
            }
            AddConnectionMenu(editor)
        }
    }
}

@Composable
private fun AddConnectionMenu(editor: JackettSettingsState) {
    Row(Modifier.padding(top = 12.dp)) {
        Box {
            OutlinedButton(onClick = { editor.addMenuOpen = true }) {
                Text(localizedText("jackettAddConnection"))
            }
            DropdownMenu(expanded = editor.addMenuOpen, onDismissRequest = { editor.addMenuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(localizedText("jackettAddRemote")) },
                    onClick = {
                        editor.addMenuOpen = false
                        editor.persist(JackettConnections.addRemote(editor.connections))
                    },
                )
                DropdownMenuItem(
                    text = { Text(localizedText("jackettAddDocker")) },
                    onClick = {
                        editor.addMenuOpen = false
                        editor.persist(JackettConnections.addDocker(editor.connections))
                    },
                )
            }
        }
    }
}

@Composable
private fun ConnectionEditor(editor: JackettSettingsState, index: Int, connection: JackettConnection) {
    val shape = RoundedCornerShape(8.dp)
    var indexersExpanded by remember(connection.id) { mutableStateOf(true) }
    val dragging = editor.draggedConnectionId == connection.id
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(
                if (dragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                shape,
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .onGloballyPositioned { editor.connectionBounds[connection.id] = it.boundsInRoot() }
            .padding(12.dp),
    ) {
        ConnectionHeader(editor, index, connection)
        when (connection) {
            is RemoteJackettInstance -> SettingBlock(localizedText("jackettSectionRemote")) {
                RemoteFields(connection) { editor.replace(it) }
            }

            is DockerJackettConnection -> {
                SettingBlock(localizedText("jackettSectionDocker")) {
                    DockerFields(connection) { editor.replace(it) }
                }
                SettingBlock(localizedText("flaresolverrTitle")) {
                    FlareSolverrFields(connection.flareSolverr) { fs ->
                        editor.replace(connection.copy(flareSolverr = fs))
                    }
                }
                SettingBlock(localizedText("jackettSectionProxy")) {
                    ProxyFields(connection, editor.proxyServers) { editor.replace(it) }
                }
            }
        }
        SettingBlock(
            title = localizedText("jackettSectionIndexers"),
            expanded = indexersExpanded,
            onToggle = { indexersExpanded = !indexersExpanded },
        ) {
            IndexerPriorityFields(editor, connection)
        }
        ConnectionFooter(editor, connection)
    }
}

@Composable
private fun ConnectionHeader(editor: JackettSettingsState, index: Int, connection: JackettConnection) {
    Row(verticalAlignment = Alignment.Top) {
        DragHandle(
            onDragStart = { editor.draggedConnectionId = connection.id },
            onDragTo = editor::dragConnectionTo,
            onDragEnd = { editor.draggedConnectionId = null },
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
                        if (connection is DockerJackettConnection) "jackettDocker" else "jackettRemote",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            StatusRow(
                editor.states[connection.id] ?: JackettConnectionState.Idle,
                Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { editor.persist(JackettConnections.moveUp(editor.connections, connection.id)) },
                enabled = index > 0,
                modifier = Modifier.size(28.dp),
            ) {
                Text("↑", style = MaterialTheme.typography.titleMedium)
            }
            IconButton(
                onClick = { editor.persist(JackettConnections.moveDown(editor.connections, connection.id)) },
                enabled = index < editor.connections.lastIndex,
                modifier = Modifier.size(28.dp),
            ) {
                Text("↓", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = { editor.removeConnection(connection) }) {
                Text(localizedText("jackettRemove"))
            }
        }
    }
}

@Composable
private fun ConnectionFooter(editor: JackettSettingsState, connection: JackettConnection) {
    Row(
        modifier = Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(onClick = { editor.checkConnection(connection) }) { Text(localizedText("jackettCheck")) }
        OutlinedButton(onClick = { openInBrowser(JackettConnections.webUrl(connection)) }) {
            Text(localizedText("jackettOpenInBrowser"))
        }
    }
}
