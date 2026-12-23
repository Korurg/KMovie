package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.ui.i18n.localizedText

/** Search field and sort chips of the audio settings list. */
@Composable
fun AudioSettingsSearchBar(
    query: String,
    sort: AudioSettingsSort,
    onQueryChanged: (String) -> Unit,
    onSortChanged: (AudioSettingsSort) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            label = { Text(localizedText("audioSettingsSearch")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = localizedText("audioSettingsSort"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AudioSettingsSort.entries.forEach { value ->
                FilterChip(
                    selected = sort == value,
                    onClick = { onSortChanged(value) },
                    label = { Text(localizedText(sortLabelKey(value))) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
    }
}

private fun sortLabelKey(sort: AudioSettingsSort): String = when (sort) {
    AudioSettingsSort.RATING -> "audioSettingsSortRating"
    AudioSettingsSort.NAME -> "audioSettingsSortName"
}
