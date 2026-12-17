package com.github.korurg.feature.jackett.ui

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.JackettConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance
import java.util.UUID

/**
 * Pure list operations for the Jackett settings screen: the priority order is the
 * list order, and a new connection gets a free id, port and config folder.
 */
object JackettConnections {
    fun moveUp(connections: List<JackettConnection>, id: String): List<JackettConnection> {
        val index = connections.indexOfFirst { it.id == id }
        if (index <= 0) return connections
        return connections.toMutableList().apply { add(index - 1, removeAt(index)) }
    }

    fun moveDown(connections: List<JackettConnection>, id: String): List<JackettConnection> {
        val index = connections.indexOfFirst { it.id == id }
        if (index < 0 || index >= connections.lastIndex) return connections
        return connections.toMutableList().apply { add(index + 1, removeAt(index)) }
    }

    fun remove(connections: List<JackettConnection>, id: String): List<JackettConnection> =
        connections.filterNot { it.id == id }

    fun nextId(connections: List<JackettConnection>): String {
        val used = connections.map { it.id }.toSet()
        while (true) {
            val candidate = "c-" + UUID.randomUUID().toString().take(8)
            if (candidate !in used) return candidate
        }
    }

    fun nextPort(connections: List<JackettConnection>, default: Int): Int {
        val used = connections.filterIsInstance<DockerJackettConnection>().map { it.port }.toSet()
        var port = default
        while (port in used) port++
        return port
    }

    fun nextFlarePort(connections: List<JackettConnection>, default: Int): Int {
        val used = connections.filterIsInstance<DockerJackettConnection>().map { it.flareSolverr.port }.toSet()
        var port = default
        while (port in used) port++
        return port
    }

    fun addRemote(connections: List<JackettConnection>): List<JackettConnection> =
        connections + RemoteJackettInstance(id = nextId(connections), name = "", url = "")

    fun addDocker(connections: List<JackettConnection>): List<JackettConnection> {
        val id = nextId(connections)
        return connections + DockerJackettConnection(
            id = id,
            name = "Jackett",
            port = nextPort(connections, DockerJackettConnection.DEFAULT_PORT),
            configPath = "jackett/$id/config",
            flareSolverr = FlareSolverrConfig(
                port = nextFlarePort(connections, FlareSolverrConfig.DEFAULT_PORT),
            ),
        )
    }

    /** The web interface address a browser should open for [connection]. */
    fun webUrl(connection: JackettConnection): String = when (connection) {
        is RemoteJackettInstance -> connection.url.trim().trimEnd('/')
        is DockerJackettConnection -> "http://127.0.0.1:${connection.port}"
    }

    fun update(config: JackettConfig, connections: List<JackettConnection>): JackettConfig =
        config.copy(connections = connections)

    /** Toggling proxy/FlareSolverr or changing their settings on a Docker connection needs a restart. */
    fun requiresRestart(previous: JackettConnection?, next: JackettConnection): Boolean {
        if (previous !is DockerJackettConnection || next !is DockerJackettConnection) return false
        return previous.useProxy != next.useProxy ||
            previous.proxyServerId != next.proxyServerId ||
            previous.flareSolverr != next.flareSolverr
    }
}
