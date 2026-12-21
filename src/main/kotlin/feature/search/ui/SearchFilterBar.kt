package com.github.korurg.feature.search.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.i18n.localizedText

/** One horizontally scrollable row of Jackett filter chips with menus inside. */
@Composable
internal fun SearchFilterBar(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.response.categories.isNotEmpty() || state.category != null) {
            CategoryFilterChip(state, callbacks.onCategorySelected)
        }
        if (state.response.qualities.isNotEmpty() || state.quality != null) {
            QualityFilterChip(state, callbacks.onQualitySelected)
        }
        if (state.response.voices.isNotEmpty() || state.voice != null) {
            VoiceFilterChip(state, callbacks.onVoiceSelected)
        }
        if (state.response.seasons.isNotEmpty() || state.season != null) {
            SeasonFilterChip(state, callbacks.onSeasonSelected)
        }
        SortFilterChip(state, callbacks.onSortSelected)
        if (state.hasFilters) {
            TextButton(onClick = callbacks.onResetFilters) {
                Text(localizedText("resetFilters"))
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(state: SearchUiState, onSelect: (String?) -> Unit) {
    val label = state.category?.let { categoryLabel(it) } ?: localizedText("all")
    FilterMenuChip(label = "${localizedText("category")}: $label", active = state.category != null) { dismiss ->
        FilterMenuItem(label = localizedText("all"), selected = state.category == null) {
            dismiss()
            onSelect(null)
        }
        state.response.categories.forEach { option ->
            FilterMenuItem(label = categoryLabel(option.value), selected = state.category == option.value) {
                dismiss()
                onSelect(option.value)
            }
        }
    }
}

@Composable
private fun QualityFilterChip(state: SearchUiState, onSelect: (VideoQuality?) -> Unit) {
    val label = state.quality?.let { qualityLabel(it) } ?: localizedText("all")
    val available = state.response.qualities.filter { it.available }.map { it.value }.toSet()
    FilterMenuChip(label = "${localizedText("quality")}: $label", active = state.quality != null) { dismiss ->
        FilterMenuItem(label = localizedText("all"), selected = state.quality == null) {
            dismiss()
            onSelect(null)
        }
        VideoQuality.entries.filter { it != VideoQuality.UNKNOWN }.forEach { option ->
            val isSelected = state.quality == option
            FilterMenuItem(
                label = qualityLabel(option),
                selected = isSelected,
                enabled = option in available || isSelected,
            ) {
                dismiss()
                onSelect(if (isSelected) null else option)
            }
        }
    }
}

@Composable
private fun VoiceFilterChip(state: SearchUiState, onSelect: (String?) -> Unit) {
    val available = state.response.voices.filter { it.available }.map { it.value }
    val label = "${localizedText("audio")}: ${state.voice ?: localizedText("all")}"
    FilterMenuChip(label = label, active = state.voice != null) { dismiss ->
        FilterMenuItem(label = localizedText("all"), selected = state.voice == null) {
            dismiss()
            onSelect(null)
        }
        state.response.voices.map { it.value }.take(MAX_VOICE_CHOICES).forEach { voice ->
            val isSelected = state.voice?.equals(voice, ignoreCase = true) == true
            val isAvailable = available.any { it.equals(voice, ignoreCase = true) }
            FilterMenuItem(
                label = voice,
                selected = isSelected,
                enabled = isAvailable || isSelected,
            ) {
                dismiss()
                onSelect(if (isSelected) null else voice)
            }
        }
    }
}

@Composable
private fun SeasonFilterChip(state: SearchUiState, onSelect: (Int?) -> Unit) {
    val available = state.response.seasons.filter { it.available }.map { it.value }.toSet()
    val label = state.season?.toString() ?: localizedText("all")
    FilterMenuChip(label = "${localizedText("seasons")}: $label", active = state.season != null) { dismiss ->
        FilterMenuItem(label = localizedText("all"), selected = state.season == null) {
            dismiss()
            onSelect(null)
        }
        state.response.seasons.map { it.value }.forEach { season ->
            val isSelected = state.season == season
            FilterMenuItem(
                label = season.toString(),
                selected = isSelected,
                enabled = season in available || isSelected,
            ) {
                dismiss()
                onSelect(if (isSelected) null else season)
            }
        }
    }
}

@Composable
private fun SortFilterChip(state: SearchUiState, onSelect: (SearchSortOption) -> Unit) {
    val arrow = if (state.descending) "↓" else "↑"
    val active = state.sort != SearchSortOption.RECOMMENDED ||
        state.descending != SearchSortOption.RECOMMENDED.defaultDescending
    FilterMenuChip(label = "${sortLabel(state.sort)} $arrow", active = active) { dismiss ->
        SearchSortOption.entries.forEach { option ->
            FilterMenuItem(label = sortLabel(option), selected = state.sort == option) {
                dismiss()
                onSelect(option)
            }
        }
    }
}

@Composable
private fun FilterMenuChip(label: String, active: Boolean, menu: @Composable (dismiss: () -> Unit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = active,
            onClick = { expanded = true },
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(label, maxLines = 1)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menu { expanded = false }
        }
    }
}

@Composable
private fun FilterMenuItem(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        enabled = enabled,
        trailingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
    )
}

private const val MAX_VOICE_CHOICES = 24
