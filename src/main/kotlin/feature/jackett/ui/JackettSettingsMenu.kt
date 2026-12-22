package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/** Entry point of the Jackett settings screen. */
@Composable
fun JackettSettingsMenu() {
    val holder: JackettSettingsStateHolder = koinInject()
    val state by holder.state.collectAsState()
    val connectionBounds = remember { mutableStateMapOf<String, Rect>() }
    LaunchedEffect(holder) {
        holder.onScreenEntered()
    }
    val actions = connectionActions(holder, state, connectionBounds)
    SettingsPage(
        title = localizedText("jackettSettings"),
        description = localizedText("jackettSettingsDescription"),
    ) {
        SettingsErrorMessage(state.messageKey)
        SettingsSection(title = localizedText("jackettConnections")) {
            Text(
                text = localizedText("jackettPriorityHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            state.connections.forEachIndexed { index, connection ->
                if (index > 0) SettingsDivider()
                ConnectionEditor(state, connection, index, actions)
            }
            AddConnectionMenu(
                onAddRemote = holder::onAddRemote,
                onAddDocker = holder::onAddDocker,
            )
        }
    }
}

private fun connectionActions(
    holder: JackettSettingsStateHolder,
    state: JackettSettingsUiState,
    connectionBounds: MutableMap<String, Rect>,
): JackettConnectionActions = object : JackettConnectionActions {
    override fun onBounds(connectionId: String, bounds: Rect) {
        connectionBounds[connectionId] = bounds
    }

    override fun onChanged(connection: JackettConnectionUi) {
        holder.onConnectionChanged(connection)
    }

    override fun onMoveUp(connectionId: String) {
        holder.onMoveConnectionUp(connectionId)
    }

    override fun onMoveDown(connectionId: String) {
        holder.onMoveConnectionDown(connectionId)
    }

    override fun onRemove(connectionId: String) {
        holder.onRemoveConnection(connectionId)
    }

    override fun onCheck(connection: JackettConnectionUi) {
        holder.onCheckConnection(connection)
    }

    override fun onDragStart(connectionId: String) {
        holder.onConnectionDragChanged(connectionId)
    }

    override fun onDragTo(rootY: Float) {
        val targetIndex = state.connections.indexOfFirst { item ->
            val bounds = connectionBounds[item.id] ?: return@indexOfFirst false
            rootY >= bounds.top && rootY <= bounds.bottom
        }
        if (targetIndex >= 0) holder.onConnectionDragTo(targetIndex)
    }

    override fun onDragEnd() {
        holder.onConnectionDragChanged(null)
    }

    override fun onLoadIndexers(connectionId: String) {
        holder.onLoadIndexers(connectionId)
    }
}

@Composable
private fun AddConnectionMenu(onAddRemote: () -> Unit, onAddDocker: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.padding(top = 12.dp)) {
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(localizedText("jackettAddConnection"))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(localizedText("jackettAddRemote")) },
                    onClick = {
                        expanded = false
                        onAddRemote()
                    },
                )
                DropdownMenuItem(
                    text = { Text(localizedText("jackettAddDocker")) },
                    onClick = {
                        expanded = false
                        onAddDocker()
                    },
                )
            }
        }
    }
}
