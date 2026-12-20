package com.github.korurg.feature.jackett.domain

import java.util.UUID

/**
 * Pure list operations for the Jackett settings screen: the priority order is the
 * list order, and a new connection gets a free id, port and config folder.
 */
object JackettConnections {
    fun moveUp(connections: List<JackettConnectionUi>, id: String): List<JackettConnectionUi> {
        val index = connections.indexOfFirst { it.id == id }
        if (index <= 0) return connections
        return connections.toMutableList().apply { add(index - 1, removeAt(index)) }
    }

    fun moveDown(connections: List<JackettConnectionUi>, id: String): List<JackettConnectionUi> {
        val index = connections.indexOfFirst { it.id == id }
        if (index < 0 || index >= connections.lastIndex) return connections
        return connections.toMutableList().apply { add(index + 1, removeAt(index)) }
    }

    fun remove(connections: List<JackettConnectionUi>, id: String): List<JackettConnectionUi> =
        connections.filterNot { it.id == id }

    fun nextId(connections: List<JackettConnectionUi>): String {
        val used = connections.map { it.id }.toSet()
        while (true) {
            val candidate = "c-" + UUID.randomUUID().toString().take(8)
            if (candidate !in used) return candidate
        }
    }

    fun nextPort(connections: List<JackettConnectionUi>, default: Int): Int {
        val used = connections.filterIsInstance<JackettConnectionUi.Docker>().map { it.port }.toSet()
        var port = default
        while (port in used) port++
        return port
    }

    fun nextFlarePort(connections: List<JackettConnectionUi>, default: Int): Int {
        val used = connections.filterIsInstance<JackettConnectionUi.Docker>().map { it.flareSolverr.port }.toSet()
        var port = default
        while (port in used) port++
        return port
    }

    fun addRemote(connections: List<JackettConnectionUi>): List<JackettConnectionUi> =
        connections + JackettConnectionUi.Remote(id = nextId(connections), name = "", url = "")

    fun addDocker(connections: List<JackettConnectionUi>): List<JackettConnectionUi> {
        val id = nextId(connections)
        return connections + JackettConnectionUi.Docker(
            id = id,
            name = "Jackett",
            port = nextPort(connections, JackettConnectionUi.Docker.DEFAULT_PORT),
            configPath = "jackett/$id/config",
            flareSolverr = FlareSolverrSettingsUi(
                port = nextFlarePort(connections, FlareSolverrSettingsUi.DEFAULT_PORT),
            ),
        )
    }

    /** The web interface address a browser should open for [connection]. */
    fun webUrl(connection: JackettConnectionUi): String = connection.webUrl

    fun moveTo(connections: List<JackettConnectionUi>, id: String, targetIndex: Int): List<JackettConnectionUi> {
        val index = connections.indexOfFirst { it.id == id }
        if (index < 0 || connections.isEmpty()) return connections
        val target = targetIndex.coerceIn(0, connections.lastIndex)
        if (index == target) return connections
        return connections.toMutableList().apply { add(target, removeAt(index)) }
    }

    /** Toggling proxy/FlareSolverr or changing their settings on a Docker connection needs a restart. */
    fun requiresRestart(previous: JackettConnectionUi?, next: JackettConnectionUi): Boolean {
        if (previous !is JackettConnectionUi.Docker || next !is JackettConnectionUi.Docker) return false
        return previous.useProxy != next.useProxy ||
            previous.proxyServerId != next.proxyServerId ||
            previous.flareSolverr != next.flareSolverr
    }
}
