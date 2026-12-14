package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.localizedText

/** Accepts a magnet, an http(s) .torrent URL or a bare 40-character infohash. */
private val INFOHASH = Regex("^[0-9a-fA-F]{40}$")

/** Manual torrent input for the torrents screen. */
@Composable
fun MagnetDialog(onDismiss: () -> Unit, onAdd: (link: String, title: String?) -> Unit) {
    var link by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    val valid = link.trim().let { value ->
        value.startsWith("magnet:") ||
            value.startsWith("http://") ||
            value.startsWith("https://") ||
            value.matches(INFOHASH)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("magnetTitle")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = { Text("magnet:?xt=urn:btih:…") },
                    singleLine = true,
                    isError = link.isNotBlank() && !valid,
                    supportingText = {
                        Text(localizedText(if (link.isNotBlank() && !valid) "magnetInvalid" else "magnetHint"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(localizedText("titleOptional")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onAdd(link.trim(), title.trim().takeIf { it.isNotEmpty() }) },
            ) { Text(localizedText("magnetAdd")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("cancel")) }
        },
    )
}
