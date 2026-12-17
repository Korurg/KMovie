package com.github.korurg.configuration.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The ordered Jackett connections: the first entry is the highest search priority.
 *
 * Older configs stored a single `remoteJackettInstance` or a `remoteJackettInstances`
 * list. Those fields are read only for migration and never written back; [normalized]
 * folds them into [connections]. A fresh install starts with one Docker connection.
 */
@Serializable
data class JackettConfig(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val connections: List<JackettConnection>? = null,
    /** Legacy instances. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("remoteJackettInstances")
    val legacyInstances: List<LegacyRemoteJackettInstance> = emptyList(),
    /** Legacy instance. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("remoteJackettInstance")
    val legacyInstance: LegacyRemoteJackettInstance? = null,
) {
    /** Connections in priority order. */
    val ordered: List<JackettConnection>
        get() = connections.orEmpty()

    /** Folds legacy fields into the unified list and fills defaults for a fresh install. */
    fun normalized(): JackettConfig {
        val existing = connections
        if (existing != null) {
            return if (legacyInstances.isNotEmpty() || legacyInstance != null) {
                copy(legacyInstances = emptyList(), legacyInstance = null)
            } else {
                this
            }
        }
        val legacy = legacyInstances.ifEmpty { listOfNotNull(legacyInstance) }
        val migrated = if (legacy.isNotEmpty()) {
            legacy.mapIndexed { index, instance ->
                RemoteJackettInstance(
                    id = "legacy-$index",
                    name = "Jackett",
                    url = instance.url,
                    apiKey = instance.apiKey,
                )
            }
        } else {
            listOf(defaultDockerConnection())
        }
        return JackettConfig(connections = migrated)
    }

    companion object {
        fun defaultDockerConnection(): DockerJackettConnection = DockerJackettConnection(id = "default")

        /** Config used on a fresh install: one Docker connection with defaults. */
        fun default(): JackettConfig = JackettConfig(connections = listOf(defaultDockerConnection()))
    }
}
