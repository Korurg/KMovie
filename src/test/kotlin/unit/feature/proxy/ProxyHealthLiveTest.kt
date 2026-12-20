package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.feature.proxy.domain.ProbeTarget
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.speed.SpeedResult
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Tag
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A live smoke test of the availability check.
 *
 * It is tagged `live` so the default `test` task does not run it: the checks leave the
 * machine and answer nothing meaningful without a network. Run it explicitly with
 * `./gradlew liveTest`. When it does run, it proves the panel shows real answers rather
 * than a list of errors.
 */
@Tag("live")
class ProxyHealthLiveTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-live")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun createHealth(): ProxyHealthService {
        val path = directory.resolve("config.json")
        Files.writeString(path, json.encodeToString(AppConfig.serializer(), AppConfig()))
        val configuration = ConfigurationService(json, path)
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
    fun `the tmdb api answers through the direct route`() {
        val reachable = runBlocking { createHealth().probe(target = apiTarget(), route = null) }

        if (!hasNetwork()) return
        assertTrue(
            reachable is Reachability.Reachable,
            "api.themoviedb.org must answer directly, got: $reachable",
        )
    }

    @Test
    fun `the speed test measures the internet link`() {
        val result = runBlocking { createHealth().speed(route = null) }

        if (!hasNetwork()) return
        val measured = result as? SpeedResult.Measured
        assertTrue(measured != null, "speed test file must download, got: $result")
        assertTrue(measured.bytes > 100_000, "a real sample, not an error page")
    }

    private fun apiTarget() = ProbeTarget(
        label = "TMDB API",
        host = "api.themoviedb.org",
        url = "https://api.themoviedb.org/3/configuration",
        local = false,
    )

    /**
     * A quick gate: the test asserts nothing when the machine is offline, so a build box
     * without egress does not fail for the wrong reason. A TCP connect is used rather than
     * ICMP, which most hosts drop.
     */
    private fun hasNetwork(): Boolean = runCatching {
        java.net.Socket().use { it.connect(InetSocketAddress("api.themoviedb.org", 443), 2_000) }
    }.isSuccess
}
