package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A Jackett instance the app talks to. The API key is never logged. */
@Serializable
@SerialName("remote")
data class RemoteJackettInstance(
    override val id: String,
    override val name: String = "",
    /** URL. */
    val url: String,
    /** API key. */
    val apiKey: String = "",
    override val indexerPriority: IndexerPriorityConfig = IndexerPriorityConfig(),
) : JackettConnection {
    override fun toString(): String = "RemoteJackettInstance(id=$id, url=$url)"
}
