package com.github.korurg.feature.collection.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.Tooltip

/** Toggle between list and poster grid of the current section. */
@Composable
internal fun CollectionViewToggle(mode: CollectionViewMode, onToggle: () -> Unit) {
    val nextKey = if (mode == CollectionViewMode.LIST) "collectionViewGrid" else "collectionViewList"
    val description = localizedText(nextKey)
    Tooltip(description) {
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = if (mode == CollectionViewMode.LIST) {
                    Icons.Default.GridView
                } else {
                    Icons.AutoMirrored.Filled.ViewList
                },
                contentDescription = description,
            )
        }
    }
}
