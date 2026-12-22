package com.github.korurg.feature.collection.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.github.korurg.ui.i18n.localizedText

/** Confirmation before deleting a title's watch history. */
@Composable
internal fun CollectionRemoveDialog(item: CollectionItemUiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("collectionRemoveTitle")) },
        text = { Text(localizedText("collectionRemoveText", "title" to item.name)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(localizedText("remove")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("cancel")) }
        },
    )
}
