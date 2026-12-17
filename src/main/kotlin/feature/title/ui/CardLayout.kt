package com.github.korurg.feature.title.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Width of the poster slot on the card header, so the hero and the skeleton agree. */
val CardPosterWidth = 106.dp

/** Card poster height. */
val CardPosterHeight = 159.dp

/** Vertical rhythm of the card blocks. */
val CardBlockSpacing = 12.dp

/**
 * Widest a content card gets.
 *
 * The window is maximized on a desktop, and a card that stretched to the full width
 * put its trailing controls a screen away from the text they belong to. The release
 * list is the exception: it is a list of long names and uses the whole width.
 */
val CardMaxWidth = 1100.dp

/** A row of small metadata values separated by dots; empty parts are dropped. */
@Composable
fun MetaLine(parts: List<String?>, modifier: Modifier = Modifier) {
    val visible = parts.filterNotNull().filter { it.isNotBlank() }
    if (visible.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        visible.forEachIndexed { index, part ->
            if (index > 0) {
                Text(
                    text = "·",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Text(
                text = part,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Placeholder of a block that has no metadata yet: one muted line inside the card, so
 * the section explains itself instead of appearing broken.
 */
@Composable
fun CardHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 2.dp),
    )
}

/**
 * Section title above the release list.
 *
 * The list is not wrapped in a card: it is the widest block of the page, and a box
 * around a full-width list reads as a wall. The title and the count are enough.
 */
@Composable
fun ReleaseSectionHeader(title: String, count: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text = count,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Small caption used under a block's title, such as the season scope of the list. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
