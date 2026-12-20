package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.DownloadSpeedMeterConfig
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.unit.shared.speed.TestDownloadServer
import com.github.korurg.unit.shared.speed.TestDownloadServerOptions
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class ProxySpeedTest {

    private val json = AppJson.file
    private val directory = Files.createTempDirectory("kmovie-proxy-speed")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `the speed check uses its own target, not the recommendation url`() {
        val server = TestDownloadServer(
            TestDownloadServerOptions(
                bodyBytes = 4L * 1024 * 1024,
                chunkBytes = 128 * 1024,
                chunkDelayMillis = 10,
            ),
        )
        try {
            val configuration = ConfigurationService(json, directory.resolve("config.json"))
            configuration.save(
                appConfig = configuration.appConfig.copy(
                    // The recommendation settings may point at a Russian speed-test file;
                    // the proxy check must not use it.
                    recommendationConfig = RecommendationConfig(speedTestUrl = "http://127.0.0.1:1/unused"),
                ),
            )
            val learning = RouteLearningStore(
                config = { configuration.appConfig.proxyConfig },
                classifier = { HostClassifier() },
                statePath = directory.resolve(RouteLearningStore.STATE_FILE_NAME),
                json = AppJson.cache,
            )
            val router = ProxyRouter(configuration, learning)
            val health = ProxyHealthService(
                configuration = configuration,
                factory = HttpClientFactory(router),
                router = router,
                speedMeter = DownloadSpeedMeter(
                    DownloadSpeedMeterConfig(
                        warmupMillis = 20,
                        warmupBytes = 64 * 1024,
                        measureWindowMillis = 400,
                        maxMeasuredBytes = 512 * 1024,
                        minTargetBytes = 256 * 1024,
                    ),
                ),
                speedTarget = { server.url },
            )

            val result = runBlocking { health.speed(route = null) }

            assertTrue(result is SpeedResult.Measured, "expected a measurement, got: $result")
        } finally {
            server.close()
        }
    }
}
