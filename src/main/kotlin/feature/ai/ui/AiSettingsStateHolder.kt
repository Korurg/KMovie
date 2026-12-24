package com.github.korurg.feature.ai.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AiConfig
import com.github.korurg.configuration.model.JevConfig
import com.github.korurg.configuration.model.LlmApiType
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
        val ai = configuration.appConfig.aiConfig
        val llm = ai.llm
        val jev = ai.jev
        return AiSettingsUiState(
            llm = LlmSettingsUiState(
                provider = llm.provider,
                apiType = LlmApiTypeOption.valueOf(llm.apiType.name),
                model = llm.model,
                address = llm.address,
                apiKey = llm.apiKey,
            ),
            jev = JevSettingsUiState(
                provider = jev.provider,
                model = jev.model,
                address = jev.address,
                apiKey = jev.apiKey,
            ),
        )
    }

    /** Saves the typed LLM provider. */
    fun onLlmProviderChanged(provider: String) {
        _state.update { it.copy(llm = it.llm.copy(provider = provider)) }
        save { ai -> ai.copy(llm = ai.llm.copy(provider = provider)) }
    }

    /** Saves the selected LLM API type. */
    fun onLlmApiTypeChanged(apiType: LlmApiTypeOption) {
        _state.update { it.copy(llm = it.llm.copy(apiType = apiType)) }
        save { ai -> ai.copy(llm = ai.llm.copy(apiType = LlmApiType.valueOf(apiType.name))) }
    }

    /** Saves the typed LLM model. */
    fun onLlmModelChanged(model: String) {
        _state.update { it.copy(llm = it.llm.copy(model = model)) }
        save { ai -> ai.copy(llm = ai.llm.copy(model = model)) }
    }

    /** Saves the typed LLM address. */
    fun onLlmAddressChanged(address: String) {
        _state.update { it.copy(llm = it.llm.copy(address = address)) }
        save { ai -> ai.copy(llm = ai.llm.copy(address = address)) }
    }

    /** Saves the typed LLM API key. */
    fun onLlmApiKeyChanged(apiKey: String) {
        _state.update { it.copy(llm = it.llm.copy(apiKey = apiKey)) }
        save { ai -> ai.copy(llm = ai.llm.copy(apiKey = apiKey)) }
    }

    /** Saves the typed JEV provider. */
    fun onJevProviderChanged(provider: String) {
        _state.update { it.copy(jev = it.jev.copy(provider = provider)) }
        save { ai ->
            ai.copy(jev = ai.jev.copy(provider = provider, apiType = JevConfig.FIXED_API_TYPE))
        }
    }

    /** Saves the typed JEV model. */
    fun onJevModelChanged(model: String) {
        _state.update { it.copy(jev = it.jev.copy(model = model)) }
        save { ai ->
            ai.copy(jev = ai.jev.copy(model = model, apiType = JevConfig.FIXED_API_TYPE))
        }
    }

    /** Saves the typed JEV address. */
    fun onJevAddressChanged(address: String) {
        _state.update { it.copy(jev = it.jev.copy(address = address)) }
        save { ai ->
            ai.copy(jev = ai.jev.copy(address = address, apiType = JevConfig.FIXED_API_TYPE))
        }
    }

    /** Saves the typed JEV API key. */
    fun onJevApiKeyChanged(apiKey: String) {
        _state.update { it.copy(jev = it.jev.copy(apiKey = apiKey)) }
        save { ai ->
            ai.copy(jev = ai.jev.copy(apiKey = apiKey, apiType = JevConfig.FIXED_API_TYPE))
        }
    }

    private fun save(transform: (AiConfig) -> AiConfig) {
        val result = configuration.updateSection { current ->
            current.copy(aiConfig = transform(current.aiConfig))
        }
        _state.update { it.copy(messageKey = if (result.isFailure) MessageKey.CONFIG_SAVE_FAILED else null) }
    }
}
