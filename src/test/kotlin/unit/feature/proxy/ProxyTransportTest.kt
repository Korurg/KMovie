package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.shared.serialization.AppJson
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The real transport: OkHttp, real sockets, a real forwarding proxy.
 *
 * This is the test that catches the failure mode the whole feature exists to avoid —
 * "a proxy is configured but the traffic quietly goes direct". A unit test of the route
 * order cannot see it; the proxy's own request counter can.
 *
 * The proxied host is a name that resolves to loopback, because a literal loopback address
 * is deliberately never proxied (TorrServer sits there). A custom DNS resolver points the
 * name at the local origin, so nothing leaves the machine.
 */
class ProxyTransportTest {

    private val directory = Files.createTempDirectory("kmovie-transport")
    private val json = AppJson.file
    private val origin = FakeOrigin("hello")
    private val proxy = FakeHttpProxy()

    private val proxiedHost = "kmovie-proxy-test.invalid"

    @AfterTest
    fun cleanUp() {
        origin.close()
        proxy.close()
        directory.toFile().deleteRecursively()
    }

    private fun client(mode: ProxyMode, server: ProxyServer = server()): HttpClient {
        val path = directory.resolve("config.json")
        Files.writeString(
            path,
            json.encodeToString(
                AppConfig.serializer(),
                AppConfig(
                    proxyConfig = ProxyConfig(mode = mode, servers = listOf(server)),
                ),
            ),
        )
        val configuration = ConfigurationService(json, path)
        val learning = RouteLearningStore(
            config = { configuration.appConfig.proxyConfig },
            classifier = { HostClassifier(configuration.appConfig.proxyConfig.excludePatterns) },
            statePath = directory.resolve(RouteLearningStore.STATE_FILE_NAME),
            json = AppJson.cache,
        )
        val factory = HttpClientFactory(
            router = ProxyRouter(configuration, learning),
            dns = Dns { listOf(InetAddress.getLoopbackAddress()) },
        )
        return factory.routed()
    }

    private fun server() = ProxyServer(id = "p1", label = "test", host = "127.0.0.1", port = proxy.port)

    private fun url() = "http://$proxiedHost:${origin.port}/hello"

    @Test
    fun `a cross-host redirect sends the new host in the Host header`() = runBlocking {
        val target = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val seenHosts = mutableListOf<String>()
        target.createContext("/final") { exchange ->
            seenHosts += exchange.requestHeaders.getFirst("Host").orEmpty()
            val bytes = "ok".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        target.start()
        val start = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        start.createContext("/start") { exchange ->
            exchange.responseHeaders.add("Location", "http://assets.test:${target.address.port}/final")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        start.start()

        try {
            val url = "http://github.test:${start.address.port}/start"
            val body = client(ProxyMode.DIRECT_ONLY).get(url).bodyAsText()

            assertEquals("ok", body)
            assertEquals(listOf("assets.test:${target.address.port}"), seenHosts)
        } finally {
            start.stop(0)
            target.stop(0)
        }
    }

    @Test
    fun `proxy preferred really goes through the proxy`() {
        val body = runBlocking { client(ProxyMode.PROXY_PREFERRED).get(url()).bodyAsText() }

        assertEquals("hello", body)
        assertEquals(1, proxy.requests.get(), "the request must have gone through the proxy")
        assertEquals("http://$proxiedHost:${origin.port}/hello", proxy.seen.single())
    }

    @Test
    fun `direct only never touches the proxy`() {
        val body = runBlocking { client(ProxyMode.DIRECT_ONLY).get(url()).bodyAsText() }

        assertEquals("hello", body)
        assertEquals(0, proxy.requests.get())
    }

    @Test
    fun `auto reaches the origin directly, without the proxy`() {
        val body = runBlocking { client(ProxyMode.AUTO).get(url()).bodyAsText() }

        assertEquals("hello", body)
        assertEquals(0, proxy.requests.get(), "auto must prefer a host that answers directly")
    }

    @Test
    fun `a dead proxy falls back to direct within the same request`() {
        val dead = ProxyServer(id = "dead", host = "127.0.0.1", port = unusedPort())

        val body = runBlocking { client(ProxyMode.PROXY_PREFERRED, dead).get(url()).bodyAsText() }

        assertEquals("hello", body, "the direct fallback must answer when the proxy is down")
    }

    @Test
    fun `proxy credentials satisfy a 407 challenge`() {
        proxy.close()
        val authenticated = FakeHttpProxy(credentials = "Basic dXNlcjpwYXNz").also { authProxy ->
            val server = ProxyServer(
                id = "auth",
                host = "127.0.0.1",
                port = authProxy.port,
                username = "user",
                password = "pass",
            )
            val body = runBlocking {
                client(ProxyMode.PROXY_PREFERRED, server).get(url()).bodyAsText()
            }
            assertEquals("hello", body)
            assertTrue(authProxy.requests.get() > 0, "the authenticated request must arrive")
            authProxy.close()
        }
        assertNotNull(authenticated)
    }

    @Test
    fun `a proxy without a login is not retried forever`() {
        proxy.close()
        val challenging = FakeHttpProxy(credentials = "Basic dXNlcjpwYXNz")
        val server = ProxyServer(id = "no-login", host = "127.0.0.1", port = challenging.port)

        // Direct is the fallback, so the call succeeds, but the proxy was challenged exactly
        // once per attempt and then abandoned.
        runCatching { runBlocking { client(ProxyMode.PROXY_PREFERRED, server).get(url()).bodyAsText() } }

        assertTrue(challenging.unauthorized.get() >= 1, "the proxy did challenge")
        assertTrue(challenging.unauthorized.get() < 10, "the client must not loop on the challenge")
        challenging.close()
    }

    private fun unusedPort(): Int = ServerSocket(0).use { it.localPort }
}
