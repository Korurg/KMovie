package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * The ordered Jackett connections: the first entry is the highest search priority.
 *
 * A fresh install starts with one Docker connection.
 */
@Serializable
data class JackettConfig(
    /** Ordered Jackett connections, highest priority first. */
    val connections: List<JackettConnection> = listOf(defaultDockerConnection()),
) {
    /** Connections in priority order. */
    val ordered: List<JackettConnection>
        get() = connections

    companion object {
        fun defaultDockerConnection(): DockerJackettConnection = DockerJackettConnection(id = "default")

        /** Config used on a fresh install: one Docker connection with defaults. */
        fun default(): JackettConfig = JackettConfig()
    }
}
