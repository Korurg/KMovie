package com.github.korurg.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.github.korurg.shared.audio.AUDIO_RATING_MAX
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.audio.orderedAudioOptions
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.RatingColor

/**
 * The first-watch dubbing picker shared by search, the title card and the shell.
 *
 * Options come in release order; the dialog shows them most wanted first. A row is
 * selected first and "Watch" starts playback with it; stars on the right update the
 * stored rating right away and never start playback. When the season is known the
 * dialog offers to remember the pick for it.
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
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = CardColor,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = modifier.widthIn(min = 360.dp, max = 420.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                AudioChoiceHeading()
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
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
                AudioChoiceButtons(
                    enabled = selected != null,
                    onDismiss = onDismiss,
                    onWatch = {
                        selected?.let { option ->
                            onPick(option, rememberForSeason && request.canRememberForSeason)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AudioChoiceHeading() {
    Text(
        text = localizedText("chooseAudio"),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = localizedText("audioChoiceHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AudioChoiceButtons(enabled: Boolean, onDismiss: () -> Unit, onWatch: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp),
        ) {
            Text(localizedText("cancel"), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(8.dp))
        Button(
            enabled = enabled,
            onClick = onWatch,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp),
        ) {
            Text(localizedText("watch"), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AudioChoiceOptions(
    options: List<AudioOption>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    onRatingChange: (AudioOption, Int) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.selectableGroup(),
    ) {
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
    val shape = RoundedCornerShape(8.dp)
    val border = if (selected) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape)
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(border)
            .clip(shape)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        ChoiceRadio(selected)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = optionSubtitle(option),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AudioRatingStars(option, onRatingChange)
    }
}

@Composable
private fun ChoiceRadio(selected: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(16.dp)
            .border(
                width = 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = CircleShape,
            ),
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}

@Composable
private fun optionSubtitle(option: AudioOption): String {
    val track = option.audioTrackIndex
    return if (track != null) {
        localizedText("audioChoiceFileTrack", "track" to track + 1)
    } else {
        localizedText("audioChoiceTrackerSource")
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
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { onRatingChange(star) })
                    .semantics { contentDescription = description },
            ) {
                Text(
                    text = if (star <= option.rating) "★" else "☆",
                    style = MaterialTheme.typography.bodySmall,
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
