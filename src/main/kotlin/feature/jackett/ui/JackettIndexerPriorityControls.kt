package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.IndexerPriorityUi
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.withIndexerPriority
import com.github.korurg.ui.i18n.localizedText

@Composable
internal fun IndexerPriorityHeader(connection: JackettConnectionUi, actions: JackettConnectionActions) {
    val priority = connection.indexerPriority
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(localizedText("jackettIndexerPriority"), style = MaterialTheme.typography.bodyLarge)
            Text(
                localizedText("jackettIndexerPriorityDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = priority.enabled,
            onCheckedChange = { enabled ->
                actions.onChanged(withIndexerPriority(connection, priority.copy(enabled = enabled)))
            },
        )
    }
}

@Composable
internal fun IndexerPriorityLoader(
    connection: JackettConnectionUi,
    loading: Boolean,
    indexers: List<JackettIndexerInfo>,
    error: String?,
    actions: JackettConnectionActions,
) {
    val priority = connection.indexerPriority
    Text(
        text = localizedText("jackettIndexerPriorityHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        Text(
            text = localizedText("jackettIndexerBatchSize"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = priority.batchSize.toString(),
            onValueChange = { text ->
                text.filter(Char::isDigit).take(BATCH_SIZE_DIGITS).toIntOrNull()
                    ?.takeIf { it in IndexerPriorityUi.MIN_BATCH_SIZE..IndexerPriorityUi.MAX_BATCH_SIZE }
                    ?.let { size ->
                        actions.onChanged(withIndexerPriority(connection, priority.copy(batchSize = size)))
                    }
            },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { actions.onLoadIndexers(connection.id) }, enabled = !loading) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Text(localizedText(if (indexers.isEmpty()) "jackettLoadIndexers" else "jackettLoadIndexersAgain"))
            }
        }
    }
    error?.takeIf { it.isNotBlank() }?.let { message ->
        Text(
            text = localizedText("jackettLoadIndexersError", "error" to message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

private const val BATCH_SIZE_DIGITS = 2
