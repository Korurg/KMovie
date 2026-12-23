package com.github.korurg.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.audio.AUDIO_RATING_MAX
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.audio.orderedAudioOptions
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.RatingColor

/**
 * The first-watch dubbing picker shared by search and the title card.
 *
 * Options come in release order; the dialog shows them most wanted first. A row is
 * selected first and "Watch" starts playback with it; stars update the stored rating
 * right away and never start playback. When the season is known the dialog offers to
 * remember the pick for it.
 */
@Composable
fun AudioChoiceDialog(
    request: AudioChoiceRequest,
    onPick: (AudioOption, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onRatingChange: (AudioOption, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ordered = remember(request.options) { orderedAudioOptions(request.options) }
    val optionKeys = remember(ordered) { ordered.map(::audioOptionKey).toSet() }
    var selectedKey by remember(optionKeys) {
        mutableStateOf(ordered.firstOrNull()?.let(::audioOptionKey))
    }
    var rememberForSeason by remember(optionKeys, request.canRememberForSeason) { mutableStateOf(false) }
    val selected = ordered.firstOrNull { audioOptionKey(it) == selectedKey } ?: ordered.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("chooseAudio")) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                AudioChoiceHint()
                AudioChoiceOptions(
                    options = ordered,
                    selectedKey = selectedKey,
                    onSelect = { selectedKey = it },
                    onRatingChange = onRatingChange,
                )
                if (request.canRememberForSeason) {
                    RememberForSeasonRow(
                        checked = rememberForSeason,
                        onChanged = { rememberForSeason = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected != null,
                onClick = {
                    selected?.let { option ->
                        onPick(option, rememberForSeason && request.canRememberForSeason)
                    }
                },
            ) {
                Text(localizedText("watch"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("cancel")) }
        },
        modifier = modifier,
    )
}

@Composable
private fun AudioChoiceHint() {
    val hint = localizedText("audioChoiceHint")
    if (hint.isNotBlank()) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AudioChoiceOptions(
    options: List<AudioOption>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    onRatingChange: (AudioOption, Int) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup()) {
        options.forEach { option ->
            val key = audioOptionKey(option)
            AudioOptionRow(
                option = option,
                selected = key == selectedKey,
                onSelect = { onSelect(key) },
                onRatingChange = { rating -> onRatingChange(option, rating) },
            )
        }
    }
}

@Composable
private fun RememberForSeasonRow(checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChanged)
            .padding(top = 8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = localizedText("audioChoiceRememberSeason"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun AudioOptionRow(
    option: AudioOption,
    selected: Boolean,
    onSelect: () -> Unit,
    onRatingChange: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(option.displayName, style = MaterialTheme.typography.titleSmall)
            AudioRatingStars(option, onRatingChange)
        }
    }
}

@Composable
private fun AudioRatingStars(option: AudioOption, onRatingChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (star in 1..AUDIO_RATING_MAX) {
            val description = localizedText(
                "audioChoiceSetRating",
                "rating" to star,
                "name" to option.displayName,
            )
            IconButton(
                onClick = { onRatingChange(star) },
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Text(
                    text = if (star <= option.rating) "★" else "☆",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (star <= option.rating) RatingColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

private fun audioOptionKey(option: AudioOption): String {
    val studioKey = option.studioId?.let { "id:$it" } ?: "name:${option.matchedName.lowercase()}"
    return "$studioKey|track:${option.audioTrackIndex}"
}
