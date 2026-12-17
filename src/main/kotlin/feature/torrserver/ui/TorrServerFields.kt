package com.github.korurg.feature.torrserver.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.localizedText

@Composable
internal fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    suffix: String,
    isError: Boolean,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = {
            onValueChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(NUMBER_DIGITS))
        },
        singleLine = true,
        enabled = enabled,
        isError = isError,
        suffix = { Text(suffix) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun PathField(value: String, onValueChange: (String) -> Unit, isError: Boolean, resolve: (String) -> String) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            supportingText = if (isError) {
                { Text(localizedText("torrServerPathInvalid")) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!isError) {
            Text(
                text = resolve(value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private const val NUMBER_DIGITS = 8
