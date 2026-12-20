package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.FlareSolverrClient
import com.github.korurg.shared.serialization.AppJson
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** FlareSolverr's health response is decoded as a typed DTO. */
class FlareSolverrClientTest {

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = HttpClient(OkHttp)
    private val flare = FlareSolverrClient(client, AppJson.network)

    @AfterTest
    fun cleanUp() {
        client.close()
        server.stop(0)
    }

    private fun baseUrl(): String = "http://127.0.0.1:${server.address.port}"

    private fun respond(body: String) {
        server.createContext("/health") { exchange ->
            val bytes = body.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @Test
    fun `an ok health response is healthy`() = runBlocking {
        respond("""{"status":"ok","message":"","version":"3.3.6"}""")

        assertTrue(flare.healthy(baseUrl()))
    }

    @Test
    fun `a non-ok or malformed health response is unhealthy`() = runBlocking {
        respond("""{"status":"error","message":"not ready"}""")

        assertFalse(flare.healthy(baseUrl()))
    }

    @Test
    fun `a malformed health body is rejected`() = runBlocking {
        respond("not json")

        assertFalse(flare.healthy(baseUrl()))
    }
}
