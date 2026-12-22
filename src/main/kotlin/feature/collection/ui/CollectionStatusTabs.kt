package com.github.korurg.feature.collection.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.ui.i18n.localizedText

/** Label key of [section]: the status label or the separate favourite label. */
internal fun CollectionSection.labelKey(): String = status?.labelKey ?: "collectionFavorite"

/** Section tabs with item counters. */
@Composable
internal fun CollectionStatusTabs(
    selected: CollectionSection,
    counts: Map<CollectionSection, Int>,
    onSelect: (CollectionSection) -> Unit,
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = selected.ordinal,
        edgePadding = 0.dp,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        CollectionSection.entries.forEach { section ->
            Tab(
                selected = section == selected,
                onClick = { onSelect(section) },
                text = { Text("${localizedText(section.labelKey())} (${counts[section] ?: 0})") },
            )
        }
    }
}
