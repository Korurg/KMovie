package com.github.korurg.feature.audio.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.github.korurg.feature.audio.ui.AudioStudioSettingsItem
import com.github.korurg.ui.i18n.localizedText

/** Confirmation before deleting a studio with its aliases and preferences. */
@Composable
fun AudioStudioDeleteDialog(studio: AudioStudioSettingsItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("audioSettingsDeleteTitle")) },
        text = { Text(localizedText("audioSettingsDeleteText", "name" to studio.name)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(localizedText("remove"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(localizedText("cancel"))
            }
        },
    )
}
