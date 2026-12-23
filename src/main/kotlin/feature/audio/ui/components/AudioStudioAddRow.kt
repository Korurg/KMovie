package com.github.korurg.feature.audio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText

/** Button that opens an inline form for adding a studio by hand. */
@Composable
fun AudioStudioAddRow(onStudioAdded: (String) -> Boolean) {
    var expanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    if (!expanded) {
        Button(onClick = { expanded = true }) {
            Text(localizedText("audioSettingsAddStudio"))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(localizedText("audioSettingsStudioName")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.End),
            ) {
                TextButton(
                    onClick = {
                        expanded = false
                        name = ""
                    },
                ) {
                    Text(localizedText("cancel"))
                }
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        if (onStudioAdded(name.trim())) {
                            name = ""
                            expanded = false
                        }
                    },
                ) {
                    Text(localizedText("audioSettingsAdd"))
                }
            }
        }
    }
}
