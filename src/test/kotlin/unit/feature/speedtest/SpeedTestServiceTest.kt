package com.github.korurg.unit.feature.speedtest

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.DownloadSpeedMeterConfig
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.unit.shared.speed.TestDownloadServer
import com.github.korurg.unit.shared.speed.TestDownloadServerOptions
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SpeedTestServiceTest {

    private val directory = Files.createTempDirectory("kmovie-speedtest")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `measure uses the configured target by default`() {
        val server = TestDownloadServer(TestDownloadServerOptions(bodyBytes = 4L * 1024 * 1024))
        val http = HttpClient(OkHttp) { expectSuccess = false }
        try {
            val configuration = ConfigurationService(
                AppJson.file,
                directory.resolve("config.json"),
            )
            configuration.save(
                appConfig = configuration.appConfig.copy(
                    recommendationConfig = RecommendationConfig(speedTestUrl = server.url),
                ),
            )
            val service = SpeedTestService(
                configuration = configuration,
                meter = DownloadSpeedMeter(
                    DownloadSpeedMeterConfig(
                        warmupMillis = 20,
                        warmupBytes = 64 * 1024,
                        measureWindowMillis = 500,
                        maxMeasuredBytes = 512 * 1024,
                        minTargetBytes = 256 * 1024,
                    ),
                ),
                clientProvider = { http },
            )

            val result = runBlocking { service.measure() }

            assertNotNull(result as? SpeedResult.Measured, "expected a measurement, got: $result")
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a blank url fails instead of silently using a hidden default`() {
        val configuration = ConfigurationService(
            AppJson.file,
            directory.resolve("blank.json"),
        )
        configuration.save(
            appConfig = configuration.appConfig.copy(
                recommendationConfig = RecommendationConfig(speedTestUrl = "   "),
            ),
        )
        var called = false
        val service = SpeedTestService(
            configuration = configuration,
            meter = DownloadSpeedMeter(),
            clientProvider = {
                called = true
                error("must not create a client for a blank URL")
            },
        )

        val result = runBlocking { service.measure() }

        assertNotNull(result as? SpeedResult.Failed)
        assertEquals(false, called)
    }
}
