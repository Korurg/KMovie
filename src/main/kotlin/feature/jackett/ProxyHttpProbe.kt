package com.github.korurg.feature.jackett

import java.net.InetSocketAddress
import java.net.Socket

/**
 * Checks whether a proxy port also speaks HTTP CONNECT.
 *
 * Jackett routes SOCKS5 through its own SocksWebProxy relay, which fails with 400 for
 * mixed proxies (Xray/Clash `mixed` inbound). Many SOCKS5 proxies also accept HTTP on the
 * same port, so we probe locally and prefer Jackett's native HTTP proxy when available.
 */
object ProxyHttpProbe {

    fun supportsHttp(host: String, port: Int): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host.trim(), port), PROBE_TIMEOUT_MILLIS)
            socket.soTimeout = PROBE_TIMEOUT_MILLIS
            val request = "CONNECT 127.0.0.1:1 HTTP/1.1\r\nHost: 127.0.0.1:1\r\n\r\n"
            socket.getOutputStream().apply {
                write(request.toByteArray(Charsets.ISO_8859_1))
                flush()
            }
            val statusLine = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1).readLine().orEmpty()
            statusLine.startsWith("HTTP/")
        }
    } catch (_: Exception) {
        false
    }

    private const val PROBE_TIMEOUT_MILLIS = 1_000
}
