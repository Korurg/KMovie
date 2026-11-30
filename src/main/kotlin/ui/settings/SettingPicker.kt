package com.github.korurg.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * A small picker for a value out of a fixed list.
 *
 * A proxy's type is one of two protocols the engine can actually use, so typing it by hand
 * only invited typos that were then silently read as HTTP.
 */
@Composable
fun <T> SettingPicker(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == selected } ?: options.firstOrNull()

    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }) {
            Text(current?.title.orEmpty())
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.title) },
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}

/** Same picker, stretched to a form row. */
@Composable
fun <T> SettingPickerWide(
    options: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
) = SettingPicker(options, selected, onSelect, Modifier.fillMaxWidth())
