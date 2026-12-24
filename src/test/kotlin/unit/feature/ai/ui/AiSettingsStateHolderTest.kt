package com.github.korurg.unit.feature.ai.ui

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AiConfig
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.LlmApiType
import com.github.korurg.configuration.model.LlmConfig
import com.github.korurg.feature.ai.domain.LlmApiTypeOption
import com.github.korurg.feature.ai.ui.AiSettingsStateHolder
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
                address = "https://api.openai.com/v1",
                apiKey = "secret",
            ),
            holder.state.value.llm,
        )
        assertNull(holder.state.value.messageKey)
    }

    @Test
    fun `editing llm fields saves them and survives a restart`() {
        val configuration = ConfigurationService(json, path)
        val holder = AiSettingsStateHolder(configuration)
        assertEquals(LlmSettingsUiState(), holder.state.value.llm)

        holder.onLlmProviderChanged("Anthropic")
        holder.onLlmApiTypeChanged(LlmApiTypeOption.MESSAGES)
        holder.onLlmAddressChanged("https://api.anthropic.com")
        holder.onLlmApiKeyChanged("secret-key")

        assertEquals(
            LlmSettingsUiState("Anthropic", LlmApiTypeOption.MESSAGES, "https://api.anthropic.com", "secret-key"),
            holder.state.value.llm,
        )
        assertNull(holder.state.value.messageKey)
        val saved = configuration.appConfig.aiConfig.llm
        assertEquals("Anthropic", saved.provider)
        assertEquals(LlmApiType.MESSAGES, saved.apiType)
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
    }
}
