package com.github.korurg.unit.shared.speed

import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.DownloadSpeedMeterConfig
import com.github.korurg.shared.speed.SpeedResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class DownloadSpeedMeterTest {

    private fun client(): HttpClient = HttpClient(OkHttp) {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            socketTimeoutMillis = 5_000
            requestTimeoutMillis = 15_000
        }
    }

    private fun meter(
        warmupMillis: Long = 50,
        warmupBytes: Long = 256 * 1024,
        measureWindowMillis: Long = 2_000,
        maxMeasuredBytes: Long = 4 * 1024 * 1024,
        minTargetBytes: Long = 1024 * 1024,
    ) = DownloadSpeedMeter(
        DownloadSpeedMeterConfig(
            warmupMillis = warmupMillis,
            warmupBytes = warmupBytes,
            measureWindowMillis = measureWindowMillis,
            maxMeasuredBytes = maxMeasuredBytes,
            minTargetBytes = minTargetBytes,
        ),
    )

    @Test
    fun `a large download is measured in the bounded steady window`() {
        val server = TestDownloadServer(TestDownloadServerOptions(bodyBytes = 8L * 1024 * 1024))
        val http = client()
        try {
            val result = runBlocking { meter().measure(server.url, http) }

            val measured = result as? SpeedResult.Measured ?: fail("expected a measurement, got: $result")
            assertTrue(measured.bytes > 0, "the sample must not be empty")
            assertTrue(measured.bytes <= 4L * 1024 * 1024, "the sample is capped, got: ${measured.bytes}")
            assertTrue(measured.bytesPerSecond > 0, "speed must be positive")
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a throttled server is not reported as an absurdly fast link`() {
        val server = TestDownloadServer(
            TestDownloadServerOptions(
                bodyBytes = 4L * 1024 * 1024,
                chunkBytes = 32 * 1024,
                chunkDelayMillis = 30,
            ),
        )
        val http = client()
        try {
            val startedAt = System.currentTimeMillis()
            val result = runBlocking {
                meter(
                    warmupMillis = 100,
                    warmupBytes = 2L * 1024 * 1024,
                    measureWindowMillis = 500,
                    maxMeasuredBytes = 4L * 1024 * 1024,
                    minTargetBytes = 512 * 1024,
                ).measure(server.url, http)
            }
            val totalMillis = System.currentTimeMillis() - startedAt

            val measured = result as? SpeedResult.Measured ?: fail("expected a measurement, got: $result")
            // 32 KB every 30 ms is about 1.1 MB/s; the range only absorbs scheduling jitter.
            assertTrue(
                measured.bytesPerSecond in 300_000..3_000_000,
                "unexpected rate: ${measured.bytesPerSecond} B/s " +
                    "(${measured.bytes} bytes in ${measured.millis} ms, total $totalMillis ms)",
            )
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a target at the minimum allowed size is measured after warm-up`() {
        val server = TestDownloadServer(TestDownloadServerOptions(bodyBytes = DownloadSpeedMeter.MIN_TARGET_BYTES))
        val http = client()
        try {
            val result = runBlocking { DownloadSpeedMeter().measure(server.url, http) }

            val measured = result as? SpeedResult.Measured ?: fail("expected a measurement, got: $result")
            assertTrue(measured.bytes > 0, "the steady window must contain bytes")
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a tiny target is rejected before it can produce a fake speed`() {
        val server = TestDownloadServer(TestDownloadServerOptions(bodyBytes = 100, declaredLength = 100))
        val http = client()
        try {
            val result = runBlocking { meter().measure(server.url, http) }

            val failed = result as? SpeedResult.Failed ?: fail("expected a refusal, got: $result")
            assertTrue(failed.detail.orEmpty().contains("too small"), "detail: ${failed.detail}")
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `an html page is refused as not a file`() {
        val server = TestDownloadServer(
            TestDownloadServerOptions(
                bodyBytes = 3L * 1024 * 1024,
                contentType = "text/html; charset=utf-8",
            ),
        )
        val http = client()
        try {
            val result = runBlocking { meter().measure(server.url, http) }

            val failed = result as? SpeedResult.Failed ?: fail("expected a refusal, got: $result")
            assertTrue(failed.detail.orEmpty().contains("not a file"), "detail: ${failed.detail}")
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a non-success response is reported with its status`() {
        val server = TestDownloadServer(TestDownloadServerOptions(bodyBytes = 0, status = "404 Not Found"))
        val http = client()
        try {
            val result = runBlocking { meter().measure(server.url, http) }

            val failed = result as? SpeedResult.Failed ?: fail("expected a refusal, got: $result")
            assertEquals("HTTP 404", failed.detail)
        } finally {
            http.close()
            server.close()
        }
    }

    @Test
    fun `a response that ends during warm-up is rejected`() {
        val server = TestDownloadServer(
            TestDownloadServerOptions(
                bodyBytes = 3L * 1024 * 1024,
                declaredLength = 3L * 1024 * 1024,
                sendBytes = 100L * 1024,
            ),
        )
        val http = client()
        try {
            val result = runBlocking {
                meter(
                    warmupMillis = 500,
                    warmupBytes = 2L * 1024 * 1024,
                    measureWindowMillis = 200,
                    maxMeasuredBytes = 1024 * 1024,
                    minTargetBytes = 512 * 1024,
                ).measure(server.url, http)
            }

            val failed = result as? SpeedResult.Failed ?: fail("expected a refusal, got: $result")
            val detail = failed.detail.orEmpty()
            assertTrue(
                detail.contains("warm-up") || detail.contains("stream"),
                "detail: ${failed.detail}",
            )
        } finally {
            http.close()
            server.close()
        }
    }
}
