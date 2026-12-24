package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/** JEV provider connection settings. */
@Serializable
data class JevConfig(
    /** Provider name or identifier. */
    val provider: String = "",
    /** Fixed request format used by the provider. */
    val apiType: String = FIXED_API_TYPE,
    /** Model name used by the provider. */
    val model: String = "",
    /** Provider server address. */
    val address: String = "",
    /** Provider API key. */
    val apiKey: String = "",
) {
    companion object {
        /** Fixed API type used by JEV. */
        const val FIXED_API_TYPE = "/decisions"
    }
}
