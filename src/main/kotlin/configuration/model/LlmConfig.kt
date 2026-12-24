package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/** LLM provider connection settings. */
@Serializable
data class LlmConfig(
    /** Provider name or identifier. */
    val provider: String = "",
    /** Request format used by the provider. */
    val apiType: LlmApiType = LlmApiType.COMPLETIONS,
    /** Model name used by the provider. */
    val model: String = "",
    /** Provider server address. */
    val address: String = "",
    /** Provider API key. */
    val apiKey: String = "",
)
