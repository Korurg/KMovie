package com.github.korurg.feature.jackett.client

import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.InetSocketAddress
import java.net.Socket

private val logger = KotlinLogging.logger {}

/**
 * Checks whether a proxy port also speaks HTTP CONNECT.
 *
 * Jackett routes SOCKS5 through its own SocksWebProxy relay, which fails with 400 for
 * mixed proxies (Xray/Clash `mixed` inbound). Many SOCKS5 proxies also accept HTTP on the
 * same port, so we probe locally and prefer Jackett's native HTTP proxy when available.
 */
object ProxyHttpProbe {

    private const val CR_CHAR = 13
    private const val LF_CHAR = 10
    private val CRLF = CR_CHAR.toChar().toString() + LF_CHAR.toChar().toString()

    fun supportsHttp(host: String, port: Int): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host.trim(), port), PROBE_TIMEOUT_MILLIS)
            socket.soTimeout = PROBE_TIMEOUT_MILLIS
            val request = "CONNECT 127.0.0.1:1 HTTP/1.1" + CRLF + "Host: 127.0.0.1:1" + CRLF + CRLF
            socket.getOutputStream().apply {
                write(request.toByteArray(Charsets.ISO_8859_1))
                flush()
            }
            val statusLine = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1).readLine().orEmpty()
            statusLine.startsWith("HTTP/")
        }
    } catch (_: Exception) {
        logger.debug { "jackett: proxy ${host.trim()}:$port did not answer the HTTP probe" }
        false
    }

    private const val PROBE_TIMEOUT_MILLIS = 1_000
}
