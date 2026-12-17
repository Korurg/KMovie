package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.ui.localizedText

@Composable
internal fun IndexerPriorityFields(editor: JackettSettingsState, connection: JackettConnection) {
    val priority = connection.indexerPriority
    val indexers = editor.indexersByConnection[connection.id].orEmpty()
    val loading = connection.id in editor.loadingIndexers
    IndexerPriorityHeader(editor, connection, priority)
    if (!priority.enabled) return
    IndexerPriorityLoader(editor, connection, priority, loading, indexers)
    if (indexers.isEmpty() && priority.order.isEmpty()) {
        Text(
            text = localizedText("jackettIndexersEmpty"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    IndexerList(editor, connection, priority, indexers)
}

@Composable
private fun IndexerList(
    editor: JackettSettingsState,
    connection: JackettConnection,
    priority: IndexerPriorityConfig,
    indexers: List<JackettIndexerInfo>,
) {
    var search by remember(connection.id) { mutableStateOf("") }
    OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        placeholder = { Text(localizedText("jackettIndexerSearch")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    val byId = indexers.associateBy { it.id }
    val query = search.trim()
    val visibleIds = priority.order.filter { id ->
        query.isEmpty() ||
            id.contains(query, ignoreCase = true) ||
            byId[id]?.title?.contains(query, ignoreCase = true) == true
    }
    if (visibleIds.isEmpty()) {
        Text(
            text = localizedText("jackettIndexersNoMatch"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp)),
    ) {
        visibleIds.forEach { id ->
            val position = priority.order.indexOf(id)
            key(id) {
                IndexerRow(editor, connection, id, position)
            }
        }
    }
}

@Composable
private fun IndexerRow(editor: JackettSettingsState, connection: JackettConnection, id: String, position: Int) {
    val priority = connection.indexerPriority
    val info = editor.indexersByConnection[connection.id].orEmpty().firstOrNull { it.id == id }
    val title = info?.title?.takeIf { it.isNotBlank() } ?: id
    val type = info?.type.orEmpty()
    val total = priority.order.size
    val rowHeightPx = with(LocalDensity.current) { ROW_HEIGHT.dp.toPx() }
    var dragging by remember(id) { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT.dp)
            .background(if (dragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp),
    ) {
        IndexerDragHandle(editor, connection, id, rowHeightPx) { dragging = it }
        IndexerPosition(position, priority)
        IndexerTitle(id, title)
        IndexerTypeBadge(type)
        IndexerRowControls(editor, connection, id, position, total)
    }
}

@Composable
private fun IndexerDragHandle(
    editor: JackettSettingsState,
    connection: JackettConnection,
    id: String,
    rowHeightPx: Float,
    onDraggingChange: (Boolean) -> Unit,
) {
    var dragY by remember(id) { mutableStateOf(0f) }
    val currentConnection by rememberUpdatedState(connection)
    Box(
        modifier = Modifier
            .pointerInput(id) {
                detectDragGestures(
                    onDragStart = {
                        onDraggingChange(true)
                        dragY = 0f
                    },
                    onDragEnd = {
                        onDraggingChange(false)
                        dragY = 0f
                    },
                    onDragCancel = {
                        onDraggingChange(false)
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragY += dragAmount.y
                        dragY = handleIndexerDrag(dragY, rowHeightPx, id, currentConnection) { order ->
                            editor.replace(
                                JackettConnections.withIndexerPriority(
                                    currentConnection,
                                    currentConnection.indexerPriority.copy(order = order),
                                ),
                            )
                        }
                    },
                )
            }
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        Text("⋮⋮", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun handleIndexerDrag(
    dragY: Float,
    rowHeightPx: Float,
    id: String,
    connection: JackettConnection,
    move: (List<String>) -> Unit,
): Float {
    val order = connection.indexerPriority.order
    val pos = order.indexOf(id)
    val threshold = rowHeightPx * DRAG_THRESHOLD_RATIO
    if (dragY > threshold && pos >= 0 && pos < order.lastIndex) {
        move(JackettConnections.moveIndexerDown(order, id))
        return 0f
    }
    if (dragY < -threshold && pos > 0) {
        move(JackettConnections.moveIndexerUp(order, id))
        return 0f
    }
    return dragY
}

@Composable
private fun IndexerPosition(position: Int, priority: IndexerPriorityConfig) {
    Text(
        text = "${position + 1}",
        style = MaterialTheme.typography.labelSmall,
        color = if ((position + 1) % priority.batchSize == 1 || priority.batchSize == 1) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.width(20.dp),
    )
}

@Composable
private fun RowScope.IndexerTitle(id: String, title: String) {
    Column(Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        if (title != id) {
            Text(
                text = id,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun IndexerTypeBadge(type: String) {
    Text(
        text = indexerTypeText(type),
        style = MaterialTheme.typography.labelSmall,
        color = indexerTypeColor(type),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun IndexerRowControls(
    editor: JackettSettingsState,
    connection: JackettConnection,
    id: String,
    position: Int,
    total: Int,
) {
    val priority = connection.indexerPriority
    val update: (List<String>) -> Unit = { order ->
        editor.replace(
            JackettConnections.withIndexerPriority(connection, priority.copy(order = order)),
        )
    }
    RowControlButton("↑↑", position > 0) { update(JackettConnections.moveIndexerToFirst(priority.order, id)) }
    RowControlButton("↑", position > 0) { update(JackettConnections.moveIndexerUp(priority.order, id)) }
    RowControlButton("↓", position < total - 1) { update(JackettConnections.moveIndexerDown(priority.order, id)) }
    RowControlButton("↓↓", position < total - 1) { update(JackettConnections.moveIndexerToLast(priority.order, id)) }
}

@Composable
private fun RowControlButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(26.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private const val ROW_HEIGHT = 44
private const val DRAG_THRESHOLD_RATIO = 0.55f
