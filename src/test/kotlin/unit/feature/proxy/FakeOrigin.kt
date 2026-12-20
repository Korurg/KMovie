package com.github.korurg.unit.feature.proxy

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * A minimal HTTP/1.1 server that answers every request with a fixed body.
 *
 * Enough for the Ktor client to complete a call without pulling in a test framework that
 * would also spawn its own engine and hide the route being tested.
 */
class FakeOrigin(private val body: String) : AutoCloseable {

    private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val closed = AtomicBoolean(false)

    val port: Int get() = socket.localPort

    init {
        thread(isDaemon = true, name = "tiny-origin") {
            while (!closed.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { client.use { handle(it) } }
            }
        }
    }

    private fun handle(client: Socket) {
        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
        if (reader.readLine() == null) return
        while (true) {
            val line = reader.readLine() ?: return
            if (line.isEmpty()) break
        }
        val bytes = body.toByteArray()
        val lineBreak = "${Char(13)}${Char(10)}"
        val response = listOf(
            "HTTP/1.1 200 OK",
            "Content-Type: text/plain",
            "Content-Length: ${bytes.size}",
            "Connection: close",
        ).joinToString(lineBreak) + lineBreak + lineBreak
        client.getOutputStream().write(response.toByteArray())
        client.getOutputStream().write(bytes)
        client.getOutputStream().flush()
    }

    override fun close() {
        closed.set(true)
        runCatching { socket.close() }
    }
}
