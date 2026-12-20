package com.github.korurg.unit.feature.proxy

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * A forwarding HTTP proxy, and the witness that a request really went through it.
 *
 * It records absolute-form request lines (what an HTTP proxy receives for a plain `http://`
 * URL) and relays the response. That counter is the difference between "the route was
 * configured" and "the route was used", which no unit test of ordering can show.
 */
class FakeHttpProxy(private val credentials: String? = null) : AutoCloseable {

    private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val closed = AtomicBoolean(false)

    /** Absolute-form URLs this proxy was asked for. */
    val seen = CopyOnWriteArrayList<String>()
    val requests = AtomicInteger(0)
    val unauthorized = AtomicInteger(0)

    val port: Int get() = socket.localPort

    init {
        thread(isDaemon = true, name = "tiny-proxy") {
            while (!closed.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { client.use { handle(it) } }
            }
        }
    }

    private fun handle(client: Socket) {
        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
        val requestLine = reader.readLine() ?: return
        val headers = mutableListOf<String>()
        while (true) {
            val line = reader.readLine() ?: return
            if (line.isEmpty()) break
            headers += line
        }

        if (credentials != null) {
            val given = headers.firstOrNull { it.startsWith("Proxy-Authorization:", ignoreCase = true) }
                ?.substringAfter(':')?.trim()
            if (given != credentials) {
                unauthorized.incrementAndGet()
                val lineBreak = "${Char(13)}${Char(10)}"
                val rejection = listOf(
                    "HTTP/1.1 407 Proxy Authentication Required",
                    """Proxy-Authenticate: Basic realm=${'"'}test${'"'}""",
                    "Content-Length: 0",
                    "Connection: close",
                ).joinToString(lineBreak) + lineBreak + lineBreak
                client.getOutputStream().write(rejection.toByteArray())
                client.getOutputStream().flush()
                return
            }
        }

        val parts = requestLine.split(' ')
        if (parts.size < 3) return
        val url = URI(parts[1])
        requests.incrementAndGet()
        seen += parts[1]

        Socket(url.host, url.port).use { upstream ->
            val path = url.rawPath.ifEmpty { "/" }
            val out = upstream.getOutputStream()
            out.write("${parts[0]} $path ${parts[2]}\r\n".toByteArray())
            headers.filterNot { it.startsWith("Proxy-", ignoreCase = true) }
                .forEach { out.write("$it\r\n".toByteArray()) }
            out.write("\r\n".toByteArray())
            out.flush()
            upstream.getInputStream().copyTo(client.getOutputStream())
            client.getOutputStream().flush()
        }
    }

    override fun close() {
        closed.set(true)
        runCatching { socket.close() }
    }
}
