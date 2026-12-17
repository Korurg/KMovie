package com.github.korurg.feature.jackett.ui

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.RemoteJackettInstance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Priority is the list order; new Docker connections avoid busy ports and folders. */
class JackettConnectionsTest {

    private val a = RemoteJackettInstance(id = "a", url = "http://a", apiKey = "k")
    private val b = RemoteJackettInstance(id = "b", url = "http://b", apiKey = "k")
    private val d = DockerJackettConnection(id = "d", port = 9117)

    @Test
    fun `moving up swaps with the previous entry`() {
        assertEquals(listOf("b", "a"), JackettConnections.moveUp(listOf(a, b), "b").map { it.id })
    }

    @Test
    fun `the first entry cannot move up and the last cannot move down`() {
        assertEquals(listOf("a", "b"), JackettConnections.moveUp(listOf(a, b), "a").map { it.id })
        assertEquals(listOf("a", "b"), JackettConnections.moveDown(listOf(a, b), "b").map { it.id })
    }

    @Test
    fun `moving down swaps with the next entry`() {
        assertEquals(listOf("b", "a"), JackettConnections.moveDown(listOf(a, b), "a").map { it.id })
    }

    @Test
    fun `a new docker connection gets a free port and an own folder`() {
        val next = JackettConnections.addDocker(listOf(d)).last() as DockerJackettConnection

        assertEquals(9118, next.port)
        assertEquals(8192, next.flareSolverr.port)
        assertEquals("jackett/${next.id}/config", next.configPath)
    }

    @Test
    fun `a new docker connection after a remote one keeps the default port`() {
        val next = JackettConnections.addDocker(listOf(a)).last() as DockerJackettConnection

        assertEquals(9117, next.port)
    }

    @Test
    fun `removing drops only the matching entry`() {
        assertEquals(listOf("a"), JackettConnections.remove(listOf(a, b), "b").map { it.id })
    }

    @Test
    fun `web url points to the local port or the remote url`() {
        assertEquals("http://127.0.0.1:9117", JackettConnections.webUrl(d))
        assertEquals(
            "https://jackett.example.com",
            JackettConnections.webUrl(
                RemoteJackettInstance(id = "r", url = "https://jackett.example.com/", apiKey = "k"),
            ),
        )
        assertTrue(JackettConnections.webUrl(d).startsWith("http://"))
    }

    @Test
    fun `toggling proxy or flaresolverr requires a restart`() {
        val withProxy = d.copy(useProxy = true)
        val withFlare = d.copy(flareSolverr = d.flareSolverr.copy(enabled = true))

        assertTrue(JackettConnections.requiresRestart(d, withProxy))
        assertTrue(JackettConnections.requiresRestart(d, withFlare))
        assertTrue(JackettConnections.requiresRestart(withProxy, withFlare.copy(useProxy = true)))
        assertFalse(JackettConnections.requiresRestart(d, d.copy(name = "renamed")))
    }

    @Test
    fun `changing proxy selection or flaresolverr settings also requires a restart`() {
        val withProxy = d.copy(useProxy = true, proxyServerId = "p1")

        assertTrue(JackettConnections.requiresRestart(withProxy, withProxy.copy(proxyServerId = "p2")))
        assertTrue(
            JackettConnections.requiresRestart(
                d,
                d.copy(flareSolverr = d.flareSolverr.copy(enabled = true, mode = FlareSolverrMode.REMOTE)),
            ),
        )
        assertTrue(
            JackettConnections.requiresRestart(
                d,
                d.copy(flareSolverr = d.flareSolverr.copy(tmpfsMb = 512)),
            ),
        )
    }

    @Test
    fun `indexer order keeps saved entries and appends new ones`() {
        val merged = JackettConnections.mergeIndexerOrder(
            existing = listOf("b", "gone", "a"),
            availableIds = listOf("a", "b", "c", "d"),
        )

        assertEquals(listOf("b", "a", "c", "d"), merged)
    }

    @Test
    fun `indexer order moves up and down`() {
        val order = listOf("a", "b", "c")

        assertEquals(listOf("b", "a", "c"), JackettConnections.moveIndexerUp(order, "b"))
        assertEquals(listOf("a", "c", "b"), JackettConnections.moveIndexerDown(order, "b"))
        assertEquals(order, JackettConnections.moveIndexerUp(order, "a"))
        assertEquals(order, JackettConnections.moveIndexerDown(order, "c"))
    }

    @Test
    fun `indexer order jumps to first and last and to a target position`() {
        val order = listOf("a", "b", "c", "d")

        assertEquals(listOf("c", "a", "b", "d"), JackettConnections.moveIndexerToFirst(order, "c"))
        assertEquals(listOf("a", "b", "d", "c"), JackettConnections.moveIndexerToLast(order, "c"))
        assertEquals(listOf("b", "a", "c", "d"), JackettConnections.moveIndexerTo(order, "b", 0))
        assertEquals(listOf("a", "c", "b"), JackettConnections.moveIndexerTo(listOf("a", "b", "c"), "b", 2))
    }

    @Test
    fun `connection can move to an arbitrary position`() {
        val connections = listOf(a, b, d)

        assertEquals(listOf("d", "a", "b"), JackettConnections.moveTo(connections, "d", 0).map { it.id })
        assertEquals(listOf("a", "b", "d"), JackettConnections.moveTo(connections, "d", 2).map { it.id })
        assertEquals(listOf("a", "b", "d"), JackettConnections.moveTo(connections, "d", 10).map { it.id })
    }
}
