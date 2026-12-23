package com.github.korurg.configuration.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/**
 * The ordered Jackett connections: the first entry is the highest search priority.
 *
 * A fresh install starts with one Docker connection.
 */
@Serializable
data class JackettConfig(
    /** Ordered Jackett connections, highest priority first. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val connections: List<JackettConnection>? = null,
) {
    /** Connections in priority order; a config without the list starts with one Docker connection. */
    val ordered: List<JackettConnection>
        get() = connections ?: listOf(defaultDockerConnection())

    companion object {
        fun defaultDockerConnection(): DockerJackettConnection = DockerJackettConnection(id = "default")

        /** Config used on a fresh install: one Docker connection with defaults. */
        fun default(): JackettConfig = JackettConfig(connections = listOf(defaultDockerConnection()))
    }
}
