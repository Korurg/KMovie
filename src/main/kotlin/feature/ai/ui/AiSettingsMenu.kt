package com.github.korurg.feature.ai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/** AI settings: the LLM and JEV provider connections. */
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
            actions = LlmSettingsActions(
                onProviderChange = stateHolder::onLlmProviderChanged,
                onApiTypeChange = stateHolder::onLlmApiTypeChanged,
                onModelChange = stateHolder::onLlmModelChanged,
                onAddressChange = stateHolder::onLlmAddressChanged,
                onApiKeyChange = stateHolder::onLlmApiKeyChanged,
            ),
        )
        JevSection(
            state = state.jev,
            onProviderChange = stateHolder::onJevProviderChanged,
            onModelChange = stateHolder::onJevModelChanged,
            onAddressChange = stateHolder::onJevAddressChanged,
            onApiKeyChange = stateHolder::onJevApiKeyChanged,
        )
    }
}

@Composable
private fun LlmSection(state: LlmSettingsUiState, actions: LlmSettingsActions) {
    SettingsSection(title = localizedText("aiLlmSection")) {
        AiProviderField(state.provider, actions.onProviderChange)
        SettingsDivider()
        LlmApiTypeField(state.apiType, actions.onApiTypeChange)
        SettingsDivider()
        AiModelField(state.model, actions.onModelChange)
        SettingsDivider()
        AiAddressField(state.address, actions.onAddressChange)
        SettingsDivider()
        AiApiKeyField(state.apiKey, actions.onApiKeyChange)
    }
}

@Composable
private fun JevSection(
    state: JevSettingsUiState,
    onProviderChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
) {
    SettingsSection(title = localizedText("aiJevSection")) {
        AiProviderField(state.provider, onProviderChange)
        SettingsDivider()
        JevApiTypeField()
        SettingsDivider()
        AiModelField(state.model, onModelChange)
        SettingsDivider()
        AiAddressField(state.address, onAddressChange)
        SettingsDivider()
        AiApiKeyField(state.apiKey, onApiKeyChange)
    }
}
