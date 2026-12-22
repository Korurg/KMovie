package com.github.korurg.ui.widgets

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor

/** Bottom-right card announcing an available update, its download or failure. */
@Composable
fun UpdateNotification(
    state: UpdateNotificationModel,
    onUpdate: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onHoverChanged: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(hovered) { onHoverChanged(hovered) }
    Surface(
        modifier = Modifier.width(320.dp).hoverable(interactionSource),
        shape = RoundedCornerShape(12.dp),
        color = CardColor,
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UpdateNotificationHeader(state, onDismiss)
            if (state.downloading) {
                UpdateNotificationProgress(state)
            } else {
                if (state.errorMessage == null) {
                    Text(
                        text = localizedText("updateAvailable", "version" to state.version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                UpdateNotificationActions(state, onUpdate, onRetry, onDismiss)
            }
        }
    }
}

@Composable
private fun UpdateNotificationHeader(state: UpdateNotificationModel, onDismiss: () -> Unit) {
    val title = when {
        state.downloading -> localizedText("updateDownloading", "version" to state.version)
        state.errorMessage != null -> localizedText("updateNotificationFailedTitle")
        else -> localizedText("updateNotificationTitle")
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (!state.downloading) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = localizedText("close"))
            }
        }
    }
}

@Composable
private fun UpdateNotificationProgress(state: UpdateNotificationModel) {
    val fraction = state.progressFraction
    if (fraction != null) {
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    state.progressText?.let { text ->
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UpdateNotificationActions(
    state: UpdateNotificationModel,
    onUpdate: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.errorMessage == null) {
            Button(onClick = onUpdate) { Text(localizedText("updateButton")) }
        } else if (state.canRetry) {
            Button(onClick = onRetry) { Text(localizedText("updateRetryButton")) }
        }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onDismiss) { Text(localizedText("updateNotificationLater")) }
    }
}
