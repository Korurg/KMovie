package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.github.korurg.ui.i18n.localizedText

/** Actions offered by one collection item row or poster card. */
internal data class CollectionItemActions(
    val onOpen: () -> Unit,
    val onContinue: () -> Unit,
    val onWatchFromStart: () -> Unit,
    val onRemoveHistory: () -> Unit,
)

/** Overflow menu of one collection item: resume, restart and history removal. */
@Composable
internal fun CollectionItemMenu(
    item: CollectionItemUiState,
    canPlay: Boolean,
    actions: CollectionItemActions,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = localizedText("collectionItemMenu"))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(localizedText("continueWatching")) },
                leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                enabled = canPlay && item.hasHistory,
                onClick = {
                    expanded = false
                    actions.onContinue()
                },
            )
            DropdownMenuItem(
                text = { Text(localizedText("collectionWatchFromStart")) },
                leadingIcon = { Icon(Icons.Default.Replay, contentDescription = null) },
                enabled = canPlay && item.hasHistory,
                onClick = {
                    expanded = false
                    actions.onWatchFromStart()
                },
            )
            DropdownMenuItem(
                text = { Text(localizedText("collectionRemoveHistory")) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                enabled = item.hasHistory,
                onClick = {
                    expanded = false
                    actions.onRemoveHistory()
                },
            )
        }
    }
}
