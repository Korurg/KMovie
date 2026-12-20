package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.ProxyHttpProbe
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Mixed proxies answer HTTP CONNECT; a non-HTTP listener does not. */
class ProxyHttpProbeTest {

    private fun withServer(response: String, block: (Int) -> Unit) {
        val server = ServerSocket(0)
        val worker = thread(isDaemon = true) {
            runCatching {
                server.accept().use { socket ->
                    socket.getInputStream().bufferedReader().readLine()
                    socket.getOutputStream().write(response.toByteArray())
                    socket.getOutputStream().flush()
                }
            }
        }
        try {
            block(server.localPort)
        } finally {
            server.close()
            worker.join(2_000)
        }
    }

    @Test
    fun `an http proxy is detected by its CONNECT response`() {
        withServer("HTTP/1.1 200 Connection established\r\n\r\n") { port ->
            assertTrue(ProxyHttpProbe.supportsHttp("127.0.0.1", port))
        }
    }

    @Test
    fun `a non-http listener is not detected as http`() {
        withServer("not http\r\n") { port ->
            assertFalse(ProxyHttpProbe.supportsHttp("127.0.0.1", port))
        }
    }

    @Test
    fun `a closed port is not detected as http`() {
        assertFalse(ProxyHttpProbe.supportsHttp("127.0.0.1", 1))
    }
}
