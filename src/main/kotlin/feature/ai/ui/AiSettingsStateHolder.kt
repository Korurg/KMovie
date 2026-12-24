package com.github.korurg.feature.ai.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.LlmApiType
import com.github.korurg.configuration.model.LlmConfig
import com.github.korurg.feature.ai.domain.LlmApiTypeOption
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** State holder of the AI settings screen. */
class AiSettingsStateHolder(private val configuration: ConfigurationService) {
    private val _state = MutableStateFlow(initialState())

    /** Current state. */
    val state: StateFlow<AiSettingsUiState> = _state.asStateFlow()

    private fun initialState(): AiSettingsUiState {
        val llm = configuration.appConfig.aiConfig.llm
        return AiSettingsUiState(
            llm = LlmSettingsUiState(
                provider = llm.provider,
                apiType = llm.apiType.toOption(),
                address = llm.address,
                apiKey = llm.apiKey,
            ),
        )
    }

    /** Saves the typed LLM provider. */
    fun onLlmProviderChanged(provider: String) {
        _state.update { it.copy(llm = it.llm.copy(provider = provider)) }
        saveLlm { it.copy(provider = provider) }
    }

    /** Saves the selected LLM API type. */
    fun onLlmApiTypeChanged(apiType: LlmApiTypeOption) {
        _state.update { it.copy(llm = it.llm.copy(apiType = apiType)) }
        saveLlm { it.copy(apiType = apiType.toConfig()) }
    }

    /** Saves the typed LLM address. */
    fun onLlmAddressChanged(address: String) {
        _state.update { it.copy(llm = it.llm.copy(address = address)) }
        saveLlm { it.copy(address = address) }
    }

    /** Saves the typed LLM API key. */
    fun onLlmApiKeyChanged(apiKey: String) {
        _state.update { it.copy(llm = it.llm.copy(apiKey = apiKey)) }
        saveLlm { it.copy(apiKey = apiKey) }
    }

    private fun saveLlm(transform: (LlmConfig) -> LlmConfig) {
        val result = configuration.updateSection { current ->
            current.copy(aiConfig = current.aiConfig.copy(llm = transform(current.aiConfig.llm)))
        }
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }

    private fun LlmApiType.toOption(): LlmApiTypeOption = when (this) {
        LlmApiType.COMPLETIONS -> LlmApiTypeOption.COMPLETIONS
        LlmApiType.RESPONSES -> LlmApiTypeOption.RESPONSES
        LlmApiType.MESSAGES -> LlmApiTypeOption.MESSAGES
    }

    private fun LlmApiTypeOption.toConfig(): LlmApiType = when (this) {
        LlmApiTypeOption.COMPLETIONS -> LlmApiType.COMPLETIONS
        LlmApiTypeOption.RESPONSES -> LlmApiType.RESPONSES
        LlmApiTypeOption.MESSAGES -> LlmApiType.MESSAGES
    }
}
