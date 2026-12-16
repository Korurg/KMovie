package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/** Old single-instance config shape, read only during migration. */
@Serializable
data class LegacyRemoteJackettInstance(
    val url: String,
    val apiKey: String = "",
)
