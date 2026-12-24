package com.github.korurg.feature.ai.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.github.korurg.feature.ai.domain.LlmApiTypeOption
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingPicker
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/** AI settings: the LLM provider connection. */
@Composable
fun AiSettingsMenu() {
    val stateHolder: AiSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    SettingsPage(
        title = localizedText("aiSettings"),
        description = localizedText("aiSettingsDescription"),
    ) {
        SettingsErrorMessage(state.messageKey)
        LlmSection(
            state = state.llm,
            onProviderChange = stateHolder::onLlmProviderChanged,
            onApiTypeChange = stateHolder::onLlmApiTypeChanged,
            onAddressChange = stateHolder::onLlmAddressChanged,
            onApiKeyChange = stateHolder::onLlmApiKeyChanged,
        )
    }
}

@Composable
private fun LlmSection(
    state: LlmSettingsUiState,
    onProviderChange: (String) -> Unit,
    onApiTypeChange: (LlmApiTypeOption) -> Unit,
    onAddressChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
) {
    SettingsSection(title = localizedText("aiLlmSection")) {
        SettingsItem(
            title = localizedText("aiProvider"),
            description = localizedText("aiProviderDescription"),
        ) {
            OutlinedTextField(
                value = state.provider,
                onValueChange = onProviderChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SettingsDivider()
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
                selected = state.apiType,
                onSelect = onApiTypeChange,
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("aiAddress"),
            description = localizedText("aiAddressDescription"),
        ) {
            OutlinedTextField(
                value = state.address,
                onValueChange = onAddressChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("aiApiKey"),
            description = localizedText("aiApiKeyDescription"),
        ) {
            OutlinedTextField(
                value = state.apiKey,
                onValueChange = onApiKeyChange,
                visualTransformation = PasswordVisualTransformation(),
                placeholder = { Text("••••••••••••••••") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun llmApiTypeTitleKey(type: LlmApiTypeOption): String = when (type) {
    LlmApiTypeOption.COMPLETIONS -> "aiApiTypeCompletions"
    LlmApiTypeOption.RESPONSES -> "aiApiTypeResponses"
    LlmApiTypeOption.MESSAGES -> "aiApiTypeMessages"
}
