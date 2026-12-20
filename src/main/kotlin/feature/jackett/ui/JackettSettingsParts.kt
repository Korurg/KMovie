package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.SuccessColor

@Composable
internal fun SettingBlock(
    title: String,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(CardColor, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (onToggle != null) {
                IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                    Text(
                        text = if (expanded) "▾" else "▸",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun DragHandle(onDragStart: () -> Unit, onDragTo: (Float) -> Unit, onDragEnd: () -> Unit) {
    val currentStart by rememberUpdatedState(onDragStart)
    val currentMove by rememberUpdatedState(onDragTo)
    val currentEnd by rememberUpdatedState(onDragEnd)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = Modifier
            .onGloballyPositioned { coordinates = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentStart() },
                    onDragEnd = { currentEnd() },
                    onDragCancel = { currentEnd() },
                    onDrag = { change, _ ->
                        change.consume()
                        val rootY = coordinates?.localToRoot(change.position)?.y ?: return@detectDragGestures
                        currentMove(rootY)
                    },
                )
            }
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text("⋮⋮", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun StatusRow(state: JackettConnectionState, modifier: Modifier = Modifier) {
    val color = when (state) {
        is JackettConnectionState.Running -> SuccessColor
        is JackettConnectionState.Failed -> MaterialTheme.colorScheme.error
        is JackettConnectionState.Preparing -> MaterialTheme.colorScheme.tertiary
        JackettConnectionState.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        if (state is JackettConnectionState.Preparing) {
            CircularProgressIndicator(Modifier.size(11.dp), strokeWidth = 2.dp)
        }
        val text = when (state) {
            JackettConnectionState.Idle -> localizedText("jackettIdle")

            is JackettConnectionState.Running -> localizedText("jackettRunning")

            is JackettConnectionState.Preparing -> localizedText(state.messageKey)

            is JackettConnectionState.Failed -> localizedText(state.messageKey) +
                state.detail?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}

@Composable
internal fun indexerTypeText(type: String): String = when (type.lowercase()) {
    "public" -> localizedText("jackettIndexerTypePublic")
    "semi-private" -> localizedText("jackettIndexerTypeSemi")
    "private" -> localizedText("jackettIndexerTypePrivate")
    else -> type.ifBlank { localizedText("unknown") }
}

@Composable
internal fun indexerTypeColor(type: String) = when (type.lowercase()) {
    "public" -> SuccessColor
    "semi-private" -> MaterialTheme.colorScheme.tertiary
    "private" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
