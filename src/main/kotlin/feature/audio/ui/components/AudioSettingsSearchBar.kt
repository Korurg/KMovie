package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.ui.i18n.localizedText

/** Search field and sort switch above the audio settings list. */
@Composable
fun AudioSettingsSearchBar(
    query: String,
    sort: AudioSettingsSort,
    onQueryChanged: (String) -> Unit,
    onSortChanged: (AudioSettingsSort) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        CompactTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = localizedText("audioSettingsSearch"),
            modifier = Modifier.weight(1f),
        )
        SortSwitch(sort = sort, onSortChanged = onSortChanged)
    }
}

@Composable
private fun SortSwitch(sort: AudioSettingsSort, onSortChanged: (AudioSettingsSort) -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), shape)
            .selectableGroup(),
    ) {
        AudioSettingsSort.entries.forEach { value ->
            val selected = sort == value
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxHeight()
                    .background(
                        if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                    )
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSortChanged(value) },
                    )
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = localizedText(sortLabelKey(value)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun sortLabelKey(sort: AudioSettingsSort): String = when (sort) {
    AudioSettingsSort.RATING -> "audioSettingsSortRating"
    AudioSettingsSort.NAME -> "audioSettingsSortName"
}
