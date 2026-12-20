package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.shared.serialization.AppJson
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The two checks the settings screen performs, both of which reported nonsense once:
 * a "ping" of 0 ms and a speed check that measured a `404` page.
 *
 * A 0 ms ping is not a fast proxy — it is a measurement bug, and it hides a route that is
 * not reachable at all. The timer therefore starts after the connect can fail, and a
 * failed attempt contributes no sample.
 */
class ProxyPingTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-ping")
    private val open = ServerSocket(0)

    @AfterTest
    fun cleanUp() {
        runCatching { open.close() }
        directory.toFile().deleteRecursively()
    }

    private fun createHealth(): ProxyHealthService {
        val configuration = ConfigurationService(json, directory.resolve("config.json"))
        val learning = RouteLearningStore(
            config = { configuration.appConfig.proxyConfig },
            classifier = { HostClassifier() },
            statePath = directory.resolve(RouteLearningStore.STATE_FILE_NAME),
            json = AppJson.cache,
        )
        val router = ProxyRouter(configuration, learning)
        return ProxyHealthService(configuration, HttpClientFactory(router), router)
    }

    @Test
    fun `an unreachable port is reported as unreachable, never as 0 ms`() {
        val closedPort = ServerSocket(0).use { it.localPort }

        val result = runBlocking {
            createHealth().ping(ProxyServerSpec(id = "p", host = "127.0.0.1", port = closedPort))
        }

        assertTrue(result is Reachability.Unreachable, "a refused connect must not become a latency")
    }

    @Test
    fun `an open port is measured`() {
        val result = runBlocking {
            createHealth().ping(ProxyServerSpec(id = "p", host = "127.0.0.1", port = open.localPort))
        }

        val reachable = result as? Reachability.Reachable
        assertTrue(reachable != null, "an open port is reachable")
        assertTrue(reachable.millis in 0..5_000, "a loopback connect is fast")
    }

    @Test
    fun `a host name is resolved before it is measured`() {
        val result = runBlocking {
            createHealth().ping(ProxyServerSpec(id = "p", host = "localhost", port = open.localPort))
        }

        assertTrue(result is Reachability.Reachable, "localhost must resolve")
    }
}
