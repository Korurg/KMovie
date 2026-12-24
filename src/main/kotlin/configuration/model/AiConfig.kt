package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/** AI settings: the LLM provider connection. */
@Serializable
data class AiConfig(
    /** LLM connection settings. */
    val llm: LlmConfig = LlmConfig(),
)
