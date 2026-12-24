package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire format used by the LLM provider. */
@Serializable
enum class LlmApiType {
    /** Chat completions format. */
    @SerialName("completions")
    COMPLETIONS,

    /** Responses format. */
    @SerialName("responses")
    RESPONSES,

    /** Messages format. */
    @SerialName("messages")
    MESSAGES,
}
