package com.github.korurg.feature.ai.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.github.korurg.feature.ai.domain.LlmApiTypeOption
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingPicker
import com.github.korurg.ui.widgets.settings.SettingsItem

/** Text field item for the provider field of an AI section. */
@Composable
internal fun AiProviderField(value: String, onValueChange: (String) -> Unit) {
    SettingsItem(
        title = localizedText("aiProvider"),
        description = localizedText("aiProviderDescription"),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Picker item for the LLM API type. */
@Composable
internal fun LlmApiTypeField(selected: LlmApiTypeOption, onSelect: (LlmApiTypeOption) -> Unit) {
    SettingsItem(
        title = localizedText("aiApiType"),
        description = localizedText("aiApiTypeDescription"),
    ) {
        SettingPicker(
            options = LlmApiTypeOption.entries.map { option ->
                Choice(
                    value = option,
                    title = localizedText(llmApiTypeTitleKey(option)),
                )
            },
            selected = selected,
            onSelect = onSelect,
        )
    }
}

/** Read-only item that shows the fixed JEV API type. */
@Composable
internal fun JevApiTypeField() {
    SettingsItem(
        title = localizedText("aiApiType"),
        description = localizedText("aiApiTypeDescription"),
    ) {
        Text(
            text = localizedText("aiApiTypeDecisions"),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** Text field item for the model field of an AI section. */
@Composable
internal fun AiModelField(value: String, onValueChange: (String) -> Unit) {
    SettingsItem(
        title = localizedText("aiModel"),
        description = localizedText("aiModelDescription"),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Text field item for the address field of an AI section. */
@Composable
internal fun AiAddressField(value: String, onValueChange: (String) -> Unit) {
    SettingsItem(
        title = localizedText("aiAddress"),
        description = localizedText("aiAddressDescription"),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Masked text field item for the API key field of an AI section. */
@Composable
internal fun AiApiKeyField(value: String, onValueChange: (String) -> Unit) {
    SettingsItem(
        title = localizedText("aiApiKey"),
        description = localizedText("aiApiKeyDescription"),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("••••••••••••••••") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun llmApiTypeTitleKey(type: LlmApiTypeOption): String = when (type) {
    LlmApiTypeOption.COMPLETIONS -> "aiApiTypeCompletions"
    LlmApiTypeOption.RESPONSES -> "aiApiTypeResponses"
    LlmApiTypeOption.MESSAGES -> "aiApiTypeMessages"
}
