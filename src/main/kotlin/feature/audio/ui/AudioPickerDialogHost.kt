package com.github.korurg.feature.audio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.korurg.feature.audio.domain.AudioOption

/**
 * Draws the dialog of [picker], if one is waiting.
 *
 * [onRatingChange] returns the refreshed options for the current release, so
 * the list the viewer keeps editing is always the one the screen re-resolves.
 */
@Composable
fun AudioPickerDialogHost(
    picker: AudioPicker,
    onRatingChange: suspend (AudioOption, Int) -> List<AudioOption>,
) {
    val pending = picker.pending ?: return
    var options by remember(pending) { mutableStateOf(pending.options) }
    AudioChoiceDialog(
        options = options,
        onPick = { picker.deliver(it) },
        onDismiss = { picker.deliver(null) },
        onRatingChange = { option, rating ->
            val updated = onRatingChange(option, rating)
            options = updated
            updated
        },
    )
}
