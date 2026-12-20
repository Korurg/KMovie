package com.github.korurg.unit.shared.speed

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Minimal HTTP server that streams a fixed number of bytes, optionally with a delay. */
class TestDownloadServer(private val options: TestDownloadServerOptions) : AutoCloseable {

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
            append("HTTP/1.1 ").append(options.status).append("\r\n")
            append("Content-Type: ").append(options.contentType).append("\r\n")
            options.declaredLength?.let { append("Content-Length: ").append(it).append("\r\n") }
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray())
        if (options.status.startsWith("200") && options.sendBytes > 0 && options.chunkBytes > 0) {
            val chunk = ByteArray(options.chunkBytes) { 'a'.code.toByte() }
            var sent = 0L
            while (sent < options.sendBytes) {
                val size = minOf(options.chunkBytes.toLong(), options.sendBytes - sent).toInt()
                output.write(chunk, 0, size)
                sent += size
                if (options.chunkDelayMillis > 0) {
                    if (sent < options.sendBytes) Thread.sleep(options.chunkDelayMillis)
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
