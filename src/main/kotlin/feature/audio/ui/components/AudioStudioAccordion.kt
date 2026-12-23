package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.ui.AudioSettingsActions
import com.github.korurg.feature.audio.ui.AudioStudioSettingsItem
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.RatingColor
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage

private const val STUDIO_RATING_STARS = 5

/** One collapsible studio row with its name, rating, aliases and delete action. */
@Composable
fun AudioStudioAccordion(
    studio: AudioStudioSettingsItem,
    messageKey: MessageKey?,
    actions: AudioSettingsActions,
    onDeleteRequested: () -> Unit,
) {
    var expanded by rememberSaveable(studio.id) { mutableStateOf(false) }
    val expandedText = localizedText(if (expanded) "audioSettingsExpanded" else "audioSettingsCollapsed")
    val toggleLabel = localizedText(
        if (expanded) "audioSettingsCollapse" else "audioSettingsExpand",
        "name" to studio.name,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { stateDescription = expandedText }
                .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded }
                .padding(vertical = 4.dp),
        ) {
            Text(
                text = if (expanded) "▾" else "▸",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .width(22.dp)
                    .clearAndSetSemantics {},
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = studio.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = localizedText("audioSettingsAliasCount", "count" to studio.aliases.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = ratingStars(studio.rating),
                style = MaterialTheme.typography.titleMedium,
                color = RatingColor,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clearAndSetSemantics {},
            )
        }
        if (expanded) {
            StudioDetails(studio, messageKey, actions, onDeleteRequested)
        }
    }
}

@Composable
private fun StudioDetails(
    studio: AudioStudioSettingsItem,
    messageKey: MessageKey?,
    actions: AudioSettingsActions,
    onDeleteRequested: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(start = 22.dp, top = 8.dp, bottom = 4.dp),
    ) {
        SettingsErrorMessage(messageKey)
        StudioRatingEditor(studio.rating, onRatingChanged = { actions.onRatingChanged(studio.id, it) })
        StudioRenameEditor(studio, onRename = { actions.onStudioRenamed(studio.id, it) })
        StudioAliasesEditor(studio, actions)
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onDeleteRequested) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = localizedText("audioSettingsDelete"),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun StudioRatingEditor(rating: Int, onRatingChanged: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = localizedText("audioRating"),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(80.dp),
        )
        for (value in 1..STUDIO_RATING_STARS) {
            val label = localizedText("audioSettingsSetRating", "rating" to value)
            IconButton(
                onClick = { onRatingChanged(value) },
                modifier = Modifier.semantics { contentDescription = label },
            ) {
                Text(
                    text = if (value <= rating) "★" else "☆",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (value <= rating) RatingColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun StudioRenameEditor(studio: AudioStudioSettingsItem, onRename: (String) -> Unit) {
    var draft by remember(studio.id, studio.name) { mutableStateOf(studio.name) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text(localizedText("audioSettingsStudioName")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(
            enabled = draft.trim().isNotEmpty() && draft.trim() != studio.name,
            onClick = { onRename(draft.trim()) },
        ) {
            Text(localizedText("audioSettingsRename"))
        }
    }
}

@Composable
private fun StudioAliasesEditor(studio: AudioStudioSettingsItem, actions: AudioSettingsActions) {
    var draft by remember(studio.id) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = localizedText("audioSettingsAliases"), style = MaterialTheme.typography.bodyMedium)
        AudioStudioAliasChips(
            aliases = studio.aliases,
            onAliasRemoved = { normalizedKey -> actions.onAliasRemoved(studio.id, normalizedKey) },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text(localizedText("audioSettingsAliasPlaceholder")) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = draft.isNotBlank(),
                onClick = {
                    if (actions.onAliasAdded(studio.id, draft.trim())) {
                        draft = ""
                    }
                },
            ) {
                Text(localizedText("audioSettingsAdd"))
            }
        }
    }
}

private fun ratingStars(rating: Int): String {
    val clamped = rating.coerceIn(0, STUDIO_RATING_STARS)
    return "★".repeat(clamped) + "☆".repeat(STUDIO_RATING_STARS - clamped)
}
