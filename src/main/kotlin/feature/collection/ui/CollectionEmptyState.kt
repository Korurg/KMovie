package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText

/** Empty, loading and error states of the collection list. */
@Composable
internal fun CollectionEmptyState(state: CollectionUiState, onRetry: () -> Unit) {
    val error = state.error
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when {
            state.loading -> {
                CircularProgressIndicator()
                Text(
                    text = localizedText("collectionLoading"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            error != null -> {
                Text(localizedText(error), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(localizedText("retry")) }
            }

            else -> Text(
                text = localizedText(if (state.query.isBlank()) "collectionEmpty" else "collectionEmptySearch"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
