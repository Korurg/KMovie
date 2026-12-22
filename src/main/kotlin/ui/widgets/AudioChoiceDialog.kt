package com.github.korurg.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.ui.i18n.localizedText

private const val MAX_RATING = 5

/**
 * The first-watch dubbing picker shared by search and the title card.
 *
 * Options come in release order; the dialog shows them most wanted first. A tap on a
 * row picks it, dismissing keeps the player's default. The rating steppers only update
 * the stored rating and dialog order — they never start playback.
 */
@Composable
fun AudioChoiceDialog(
    options: List<AudioOption>,
    onPick: (AudioOption) -> Unit,
    onDismiss: () -> Unit,
    onRatingChange: (AudioOption, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ordered = remember(options) { options.sortedByDescending { it.rating } }
    val hint = localizedText("audioChoiceHint")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("chooseAudio")) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (hint.isNotBlank()) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                ordered.forEach { option ->
                    AudioOptionRow(
                        option = option,
                        onPick = { onPick(option) },
                        onRatingChange = { delta -> onRatingChange(option, option.rating + delta) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("cancel")) }
        },
        modifier = modifier,
    )
}

@Composable
private fun AudioOptionRow(option: AudioOption, onPick: () -> Unit, onRatingChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPick).padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(option.displayName, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${stars(option.rating)} · ${localizedText("audioRating")}: ${option.rating}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { onRatingChange(-1) }, enabled = option.rating > 1) {
            Text("-")
        }
        TextButton(onClick = { onRatingChange(+1) }, enabled = option.rating < MAX_RATING) {
            Text("+")
        }
    }
}

private fun stars(rating: Int): String = "\u2605".repeat(rating) + "\u2606".repeat(MAX_RATING - rating)
