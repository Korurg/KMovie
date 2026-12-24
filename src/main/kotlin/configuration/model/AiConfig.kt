package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/** AI settings: the LLM and JEV provider connections. */
@Serializable
data class AiConfig(
    /** LLM connection settings. */
    val llm: LlmConfig = LlmConfig(),
    /** JEV connection settings. */
    val jev: JevConfig = JevConfig(),
)
