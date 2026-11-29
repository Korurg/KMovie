package com.github.korurg.configuration.data

import kotlinx.serialization.Serializable

/** A Jackett instance the app talks to. The API key is never logged. */
@Serializable
data class RemoteJackettInstance(
    val url: String,
    val apiKey: String = "",
)
