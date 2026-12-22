package com.github.korurg.feature.title.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.ui.i18n.localizedText

/** Compact collection status picker and the separate favourite toggle of the title card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TitleStatusBar(
    status: TitleStatus?,
    favorite: Boolean,
    onStatusSelected: (TitleStatus) -> Unit,
    onFavoriteToggle: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TitleStatus.entries.forEach { option ->
            FilterChip(
                selected = status == option,
                onClick = { onStatusSelected(option) },
                label = { Text(localizedText(option.labelKey)) },
                colors = statusChipColors(),
            )
        }
        FilterChip(
            selected = favorite,
            onClick = onFavoriteToggle,
            label = { Text(localizedText("collectionFavorite")) },
            leadingIcon = {
                Icon(
                    imageVector = if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            colors = statusChipColors(),
        )
    }
}

@Composable
private fun statusChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
)
