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
import com.github.korurg.feature.jackett.domain.IndexerPriorityUi
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.moveIndexerDown
import com.github.korurg.feature.jackett.domain.moveIndexerToFirst
import com.github.korurg.feature.jackett.domain.moveIndexerToLast
import com.github.korurg.feature.jackett.domain.moveIndexerUp
import com.github.korurg.feature.jackett.domain.withIndexerPriority
import com.github.korurg.ui.i18n.localizedText

@Composable
internal fun IndexerPriorityFields(
    connection: JackettConnectionUi,
    indexers: List<JackettIndexerInfo>,
    loading: Boolean,
    error: String?,
    actions: JackettConnectionActions,
) {
    val priority = connection.indexerPriority
    IndexerPriorityHeader(connection, actions)
    if (!priority.enabled) return
    IndexerPriorityLoader(connection, loading, indexers, error, actions)
    if (indexers.isEmpty() && priority.order.isEmpty()) {
        Text(
            text = localizedText("jackettIndexersEmpty"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    IndexerList(connection, indexers, actions)
}

@Composable
private fun IndexerList(
    connection: JackettConnectionUi,
    indexers: List<JackettIndexerInfo>,
    actions: JackettConnectionActions,
) {
    val priority = connection.indexerPriority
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
                IndexerRow(connection, id, position, byId[id], actions)
            }
        }
    }
}

@Composable
private fun IndexerRow(
    connection: JackettConnectionUi,
    id: String,
    position: Int,
    info: JackettIndexerInfo?,
    actions: JackettConnectionActions,
) {
    val title = info?.title?.takeIf { it.isNotBlank() } ?: id
    val type = info?.type.orEmpty()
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
        IndexerDragHandle(connection, id, rowHeightPx, onDraggingChange = { dragging = it }, actions = actions)
        IndexerPosition(position, connection.indexerPriority)
        IndexerTitle(id, title)
        IndexerTypeBadge(type)
        IndexerRowControls(connection, id, position, actions)
    }
}

@Composable
private fun IndexerDragHandle(
    connection: JackettConnectionUi,
    id: String,
    rowHeightPx: Float,
    onDraggingChange: (Boolean) -> Unit,
    actions: JackettConnectionActions,
) {
    var dragY by remember(id) { mutableStateOf(0f) }
    val currentConnection by rememberUpdatedState(connection)
    val currentActions by rememberUpdatedState(actions)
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
                        dragY = handleIndexerDrag(dragY, rowHeightPx, id, currentConnection, currentActions)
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
    connection: JackettConnectionUi,
    actions: JackettConnectionActions,
): Float {
    val priority = connection.indexerPriority
    val order = priority.order
    val pos = order.indexOf(id)
    val threshold = rowHeightPx * DRAG_THRESHOLD_RATIO
    if (dragY > threshold && pos >= 0 && pos < order.lastIndex) {
        actions.onChanged(withIndexerPriority(connection, priority.copy(order = moveIndexerDown(order, id))))
        return 0f
    }
    if (dragY < -threshold && pos > 0) {
        actions.onChanged(withIndexerPriority(connection, priority.copy(order = moveIndexerUp(order, id))))
        return 0f
    }
    return dragY
}

@Composable
private fun IndexerPosition(position: Int, priority: IndexerPriorityUi) {
    val batchSize = priority.batchSize.coerceAtLeast(IndexerPriorityUi.MIN_BATCH_SIZE)
    Text(
        text = "${position + 1}",
        style = MaterialTheme.typography.labelSmall,
        color = if ((position + 1) % batchSize == 1 || batchSize == 1) {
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
    connection: JackettConnectionUi,
    id: String,
    position: Int,
    actions: JackettConnectionActions,
) {
    val priority = connection.indexerPriority
    val total = priority.order.size
    val update: (List<String>) -> Unit = { order ->
        actions.onChanged(withIndexerPriority(connection, priority.copy(order = order)))
    }
    RowControlButton("↑↑", position > 0) { update(moveIndexerToFirst(priority.order, id)) }
    RowControlButton("↑", position > 0) { update(moveIndexerUp(priority.order, id)) }
    RowControlButton("↓", position < total - 1) { update(moveIndexerDown(priority.order, id)) }
    RowControlButton("↓↓", position < total - 1) { update(moveIndexerToLast(priority.order, id)) }
}

@Composable
private fun RowControlButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(26.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private const val ROW_HEIGHT = 44
private const val DRAG_THRESHOLD_RATIO = 0.55f
