package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText

/** Manual torrent input for the torrents screen. */
@Composable
fun MagnetDialog(state: TorrentsUiState, actions: TorrentsActions) {
    AlertDialog(
        onDismissRequest = actions.onMagnetDismissed,
        title = { Text(localizedText("magnetTitle")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.magnetLink,
                    onValueChange = actions.onMagnetLinkChanged,
                    placeholder = { Text("magnet:?xt=urn:btih:…") },
                    singleLine = true,
                    isError = state.magnetLink.isNotBlank() && !state.magnetLinkValid,
                    supportingText = {
                        Text(
                            localizedText(
                                if (state.magnetLink.isNotBlank() && !state.magnetLinkValid) {
                                    "magnetInvalid"
                                } else {
                                    "magnetHint"
                                },
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.magnetTitle,
                    onValueChange = actions.onMagnetTitleChanged,
                    label = { Text(localizedText("titleOptional")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = state.magnetLinkValid,
                onClick = actions.onMagnetSubmitted,
            ) { Text(localizedText("magnetAdd")) }
        },
        dismissButton = {
            TextButton(onClick = actions.onMagnetDismissed) { Text(localizedText("cancel")) }
        },
    )
}
