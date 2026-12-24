package com.github.korurg.unit.feature.ai.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AiConfig
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.JevConfig
import com.github.korurg.configuration.model.LlmApiType
import com.github.korurg.configuration.model.LlmConfig
import com.github.korurg.feature.ai.domain.LlmApiTypeOption
import com.github.korurg.feature.ai.ui.AiSettingsStateHolder
import com.github.korurg.feature.ai.ui.JevSettingsUiState
import com.github.korurg.feature.ai.ui.LlmSettingsUiState
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.serialization.AppJson
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AiSettingsStateHolderTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-ai-settings")
    private val path = directory.resolve("config.json")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `initial values are read from the saved llm settings`() {
        val configuration = ConfigurationService(json, path)
        configuration.save(
            appConfig = AppConfig(
                aiConfig = AiConfig(
                    llm = LlmConfig(
                        provider = "OpenAI",
                        apiType = LlmApiType.RESPONSES,
                        model = "gpt-4.1",
                        address = "https://api.openai.com/v1",
                        apiKey = "secret",
                    ),
                ),
            ),
        )

        val holder = AiSettingsStateHolder(ConfigurationService(json, path))

        assertEquals(
            LlmSettingsUiState(
                provider = "OpenAI",
                apiType = LlmApiTypeOption.RESPONSES,
                model = "gpt-4.1",
                address = "https://api.openai.com/v1",
                apiKey = "secret",
            ),
            holder.state.value.llm,
        )
        assertNull(holder.state.value.messageKey)
    }

    @Test
    fun `initial values are read from the saved jev settings`() {
        val configuration = ConfigurationService(json, path)
        configuration.save(
            appConfig = AppConfig(
                aiConfig = AiConfig(
                    jev = JevConfig(
                        provider = "JEV",
                        model = "jev-model",
                        address = "https://jev.local",
                        apiKey = "jev-secret",
                    ),
                ),
            ),
        )

        val holder = AiSettingsStateHolder(ConfigurationService(json, path))

        assertEquals(
            JevSettingsUiState(
                provider = "JEV",
                model = "jev-model",
                address = "https://jev.local",
                apiKey = "jev-secret",
            ),
            holder.state.value.jev,
        )
        assertNull(holder.state.value.messageKey)
    }

    @Test
    fun `editing jev fields saves them independently and keeps decisions type`() {
        val configuration = ConfigurationService(json, path)
        val holder = AiSettingsStateHolder(configuration)

        holder.onLlmProviderChanged("OpenAI")
        holder.onJevProviderChanged("JEV")
        holder.onJevModelChanged("jev-model")
        holder.onJevAddressChanged("https://jev.local")
        holder.onJevApiKeyChanged("jev-secret")

        assertEquals(
            JevSettingsUiState("JEV", "jev-model", "https://jev.local", "jev-secret"),
            holder.state.value.jev,
        )
        assertNull(holder.state.value.messageKey)
        val saved = configuration.appConfig.aiConfig
        assertEquals("OpenAI", saved.llm.provider)
        assertEquals("JEV", saved.jev.provider)
        assertEquals("jev-model", saved.jev.model)
        assertEquals("/decisions", saved.jev.apiType)
        assertEquals("https://jev.local", saved.jev.address)
        assertEquals("jev-secret", saved.jev.apiKey)
        val stored = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("jev").jsonObject
            .getValue("apiType").jsonPrimitive.content
        assertEquals("/decisions", stored)

        val restarted = AiSettingsStateHolder(ConfigurationService(json, path))
        assertEquals(holder.state.value.jev, restarted.state.value.jev)
        assertEquals("OpenAI", restarted.state.value.llm.provider)
        assertNull(restarted.state.value.messageKey)
    }

    @Test
    fun `saving a jev field restores the fixed decisions type`() {
        val configuration = ConfigurationService(json, path)
        configuration.save(
            appConfig = configuration.appConfig.copy(
                aiConfig = AiConfig(jev = JevConfig(apiType = "/changed")),
            ),
        )
        val holder = AiSettingsStateHolder(configuration)

        holder.onJevProviderChanged("JEV")

        assertEquals("/decisions", configuration.appConfig.aiConfig.jev.apiType)
    }

    @Test
    fun `editing llm fields saves them and survives a restart`() {
        val configuration = ConfigurationService(json, path)
        val holder = AiSettingsStateHolder(configuration)
        assertEquals(LlmSettingsUiState(), holder.state.value.llm)

        holder.onLlmProviderChanged("Anthropic")
        holder.onLlmApiTypeChanged(LlmApiTypeOption.MESSAGES)
        holder.onLlmModelChanged("claude-sonnet")
        holder.onLlmAddressChanged("https://api.anthropic.com")
        holder.onLlmApiKeyChanged("secret-key")

        assertEquals(
            LlmSettingsUiState(
                provider = "Anthropic",
                apiType = LlmApiTypeOption.MESSAGES,
                model = "claude-sonnet",
                address = "https://api.anthropic.com",
                apiKey = "secret-key",
            ),
            holder.state.value.llm,
        )
        assertNull(holder.state.value.messageKey)
        val saved = configuration.appConfig.aiConfig.llm
        assertEquals("Anthropic", saved.provider)
        assertEquals(LlmApiType.MESSAGES, saved.apiType)
        assertEquals("claude-sonnet", saved.model)
        assertEquals("https://api.anthropic.com", saved.address)
        assertEquals("secret-key", saved.apiKey)
        val stored = json.parseToJsonElement(path.readText()).jsonObject
            .getValue("aiConfig").jsonObject
            .getValue("llm").jsonObject
            .getValue("apiType").jsonPrimitive.content
        assertEquals("messages", stored)

        val restarted = AiSettingsStateHolder(ConfigurationService(json, path))
        assertEquals(holder.state.value.llm, restarted.state.value.llm)
        assertNull(restarted.state.value.messageKey)
    }

    @Test
    fun `editing api type stores the wire code of every option`() {
        val configuration = ConfigurationService(json, path)
        val holder = AiSettingsStateHolder(configuration)
        val codes = mapOf(
            LlmApiTypeOption.COMPLETIONS to "completions",
            LlmApiTypeOption.RESPONSES to "responses",
            LlmApiTypeOption.MESSAGES to "messages",
        )

        codes.forEach { (option, code) ->
            holder.onLlmApiTypeChanged(option)
            val stored = json.parseToJsonElement(path.readText()).jsonObject
                .getValue("aiConfig").jsonObject
                .getValue("llm").jsonObject
                .getValue("apiType").jsonPrimitive.content
            assertEquals(code, stored)
        }
    }

    @Test
    fun `a failed save shows the error and keeps the previous config`() {
        val blocked = directory.resolve("blocked")
        Files.writeString(blocked, "not a directory")
        val configuration = ConfigurationService(json, blocked.resolve("config.json"))
        val holder = AiSettingsStateHolder(configuration)

        holder.onLlmProviderChanged("OpenAI")

        assertEquals("OpenAI", holder.state.value.llm.provider)
        assertEquals(MessageKey.CONFIG_SAVE_FAILED, holder.state.value.messageKey)
        assertEquals("", configuration.appConfig.aiConfig.llm.provider)

        holder.onJevProviderChanged("JEV")

        assertEquals("JEV", holder.state.value.jev.provider)
        assertEquals(MessageKey.CONFIG_SAVE_FAILED, holder.state.value.messageKey)
        assertEquals("", configuration.appConfig.aiConfig.jev.provider)
    }
}
