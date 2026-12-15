package com.github.korurg.shared.speed

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Minimal HTTP server that streams a fixed number of bytes, optionally with a delay. */
class TestDownloadServer(
    bodyBytes: Long,
    private val contentType: String = "application/octet-stream",
    private val status: String = "200 OK",
    private val chunkBytes: Int = 64 * 1024,
    private val chunkDelayMillis: Long = 0,
    private val declaredLength: Long? = bodyBytes,
    private val sendBytes: Long = bodyBytes,
) : AutoCloseable {

    private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    private val closed = AtomicBoolean(false)

    val port: Int get() = socket.localPort
    val url: String get() = "http://127.0.0.1:$port/file"

    init {
        thread(isDaemon = true, name = "test-download-origin") {
            while (!closed.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { client.use { runCatching { handle(it) } } }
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
        val output = client.getOutputStream()
        val headers = buildString {
            append("HTTP/1.1 ").append(status).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            declaredLength?.let { append("Content-Length: ").append(it).append("\r\n") }
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray())
        if (status.startsWith("200") && sendBytes > 0 && chunkBytes > 0) {
            val chunk = ByteArray(chunkBytes) { 'a'.code.toByte() }
            var sent = 0L
            while (sent < sendBytes) {
                val size = minOf(chunkBytes.toLong(), sendBytes - sent).toInt()
                output.write(chunk, 0, size)
                sent += size
                if (chunkDelayMillis > 0) {
                    if (sent < sendBytes) Thread.sleep(chunkDelayMillis)
                }
            }
        }
        output.flush()
    }

    override fun close() {
        closed.set(true)
        runCatching { socket.close() }
    }
}
