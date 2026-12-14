package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.ui.localizedText

/** One chip per filter, with the number of matching torrents. */
@Composable
fun TorrentFilterChips(
    torrents: List<TorrentStatus>,
    selected: TorrentFilter,
    onSelect: (TorrentFilter) -> Unit,
) {
    val counts = remember(torrents) {
        TorrentFilter.entries.associateWith { filter -> torrents.count { filter.matches(it) } }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        TorrentFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text("${localizedText(filter.labelKey)} ${counts[filter] ?: 0}") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}
