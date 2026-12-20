package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.JackettNativeClient
import com.github.korurg.shared.serialization.AppJson
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Readiness uses the anonymous /health endpoint, not the cookie-protected root. */
class JackettNativeClientTest {

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = HttpClient(OkHttp) { expectSuccess = true }
    private val native = JackettNativeClient(client, AppJson.network)

    @AfterTest
    fun cleanUp() {
        client.close()
        server.stop(0)
    }

    private fun start() {
        server.createContext("/health") { exchange ->
            val body = """{"status":"OK"}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/") { exchange ->
            val body = "Cookies required".toByteArray()
            exchange.sendResponseHeaders(400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
    }

    private fun baseUrl(): String = "http://127.0.0.1:${server.address.port}"

    @Test
    fun `a running jackett is reachable through health`() = runBlocking {
        start()

        assertTrue(native.reachable(baseUrl()))
    }

    @Test
    fun `a stopped jackett is not reachable`() = runBlocking {
        assertFalse(native.reachable("http://127.0.0.1:1"))
    }

    @Test
    fun `a caps response confirms the api key over the torznab endpoint`() = runBlocking {
        server.createContext("/api/v2.0/indexers/all/results/torznab/api") { exchange ->
            val body = """<caps><server title="Jackett" version="0.22" /></caps>""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/xml")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()

        assertTrue(native.apiKeyValid(baseUrl(), "key"))
    }

    @Test
    fun `a slow search outlives the default http timeout`() = runBlocking {
        server.createContext("/api/v2.0/indexers/all/results") { exchange ->
            Thread.sleep(300)
            val body = """{"Results":[],"Indexers":[]}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val shortTimeoutClient = HttpClient(OkHttp) {
            expectSuccess = true
            install(HttpTimeout) {
                requestTimeoutMillis = 100
                socketTimeoutMillis = 100
                connectTimeoutMillis = 100
            }
        }
        try {
            val result = JackettNativeClient(shortTimeoutClient, AppJson.network).search(baseUrl(), "key", "шерлок")

            assertEquals(emptyList(), result.items)
        } finally {
            shortTimeoutClient.close()
        }
    }
}
