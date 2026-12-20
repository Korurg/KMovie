package com.github.korurg.feature.title.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.domain.TitleSort
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.UnavailableChipContainer
import com.github.korurg.ui.theme.UnavailableChipLabel

/** Label plus its chips, one row per filter. */
@Composable
internal fun FilterRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
internal fun CategoryChips(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        AllChip(selected == null) { onSelect(null) }
        categories.forEach { category ->
            val isSelected = category == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected) null else category) },
                label = { Text(categoryLabel(category)) },
                colors = chipColors(isSelected),
            )
        }
    }
}

@Composable
internal fun QualityChips(selected: VideoQuality?, available: Set<VideoQuality>, onSelect: (VideoQuality?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AllChip(selected == null) { onSelect(null) }
        VideoQuality.entries
            .filter { it != VideoQuality.UNKNOWN }
            .forEach { option ->
                val isSelected = selected == option
                FilterChip(
                    selected = isSelected,
                    enabled = option in available || isSelected,
                    onClick = { onSelect(if (isSelected) null else option) },
                    label = { Text(qualityLabel(option)) },
                    colors = chipColors(isSelected, isSelected && option !in available),
                )
            }
    }
}

@Composable
internal fun VoiceChips(voices: List<String>, available: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    // A long list of voices is not usable as chips, so only the first are shown.
    val visible = remember(voices) { voices.take(MAX_VOICE_CHIPS) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        AllChip(selected == null) { onSelect(null) }
        visible.forEach { voice ->
            val isSelected = selected?.equals(voice, ignoreCase = true) == true
            val isAvailable = available.any { it.equals(voice, ignoreCase = true) }
            FilterChip(
                selected = isSelected,
                enabled = isAvailable || isSelected,
                onClick = { onSelect(if (isSelected) null else voice) },
                label = { Text(voice) },
                colors = chipColors(isSelected, isSelected && !isAvailable),
            )
        }
    }
}

@Composable
internal fun SeasonChips(seasons: List<Int>, available: Set<Int>, selected: Int?, onSelect: (Int?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AllChip(selected == null) { onSelect(null) }
        seasons.forEach { season ->
            val isSelected = selected == season
            FilterChip(
                selected = isSelected,
                enabled = season in available || isSelected,
                onClick = { onSelect(if (isSelected) null else season) },
                label = { Text(season.toString()) },
                colors = chipColors(isSelected, isSelected && season !in available),
            )
        }
    }
}

@Composable
internal fun SortChips(selected: TitleSort, descending: Boolean, onSortSelect: (TitleSort) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleSort.entries.forEach { option ->
            val isSelected = selected == option
            FilterChip(
                selected = isSelected,
                onClick = { onSortSelect(option) },
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(sortLabel(option))
                        if (isSelected) {
                            Icon(
                                imageVector = if (descending) {
                                    Icons.Filled.ArrowDownward
                                } else {
                                    Icons.Filled.ArrowUpward
                                },
                                contentDescription = localizedText(if (descending) "sortDesc" else "sortAsc"),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                },
                colors = chipColors(isSelected),
            )
        }
    }
}

@Composable
private fun AllChip(selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(localizedText("all")) },
        colors = chipColors(selected),
    )
}

@Composable
private fun chipColors(
    @Suppress("UNUSED_PARAMETER") selected: Boolean,
    unavailableSelected: Boolean = false,
): SelectableChipColors {
    val colors = MaterialTheme.colorScheme
    return FilterChipDefaults.filterChipColors(
        containerColor = colors.surface,
        labelColor = colors.onSurface,
        selectedContainerColor = if (unavailableSelected) UnavailableChipContainer else colors.primary,
        selectedLabelColor = if (unavailableSelected) UnavailableChipLabel else colors.onPrimary,
    )
}

@Composable
internal fun sortLabel(option: TitleSort): String = when (option) {
    TitleSort.RECOMMENDED -> localizedText("sortByRecommended")
    TitleSort.PEERS -> localizedText("sortByPeers")
    TitleSort.SIZE -> localizedText("sortBySize")
    TitleSort.QUALITY -> localizedText("sortByQuality")
}

@Composable
internal fun qualityLabel(quality: VideoQuality): String = when (quality) {
    VideoQuality.P1440 -> localizedText("quality2k")
    VideoQuality.P2160 -> localizedText("quality4k")
    VideoQuality.UNKNOWN -> localizedText("unknown")
    else -> quality.label
}

@Composable
internal fun categoryLabel(value: String): String {
    val number = value.toIntOrNull() ?: return value
    val key = when (number / 1000) {
        1 -> "categoryConsole"
        2 -> "categoryMovies"
        3 -> "categoryAudio"
        4 -> "categoryPc"
        5 -> "categoryTv"
        6 -> "categoryAdult"
        7 -> "categoryBooks"
        8 -> "categoryOther"
        else -> return "${localizedText("category")} $value"
    }
    return localizedText(key)
}

private const val MAX_VOICE_CHIPS = 24
