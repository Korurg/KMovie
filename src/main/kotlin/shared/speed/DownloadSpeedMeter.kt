package com.github.korurg.shared.speed

import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import java.nio.ByteBuffer

private val logger = KotlinLogging.logger {}

/**
 * Measures a real download once, in one place.
 *
 * The number must mean the same thing for the proxy check and for the connection limit.
 * A tiny object (an image of a couple of megabytes) finishes before TCP even leaves its
 * slow start, which is why it reported absurdly high speeds. The meter therefore:
 *  - rejects a target whose declared length is below [minTargetBytes];
 *  - skips a warm-up slice so slow start is not counted;
 *  - measures a bounded steady window, either [measureWindowMillis] or [maxMeasuredBytes];
 *  - caps the sample so a fast link stays cheap.
 *
 * Only HTTP status, content type and body are inspected here; routing is the caller's
 * client, so a pinned proxy client measures that proxy and a direct client measures the
 * connection.
 */
class DownloadSpeedMeter(
    private val config: DownloadSpeedMeterConfig = DownloadSpeedMeterConfig(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun measure(url: String, client: HttpClient): SpeedResult = withContext(ioDispatcher) {
        if (url.isBlank()) {
            logger.warn { "speedtest: URL is not configured" }
            return@withContext SpeedResult.Failed("empty URL")
        }
        runCatchingCancellable { measureOrFail(url, client) }.getOrElse { error ->
            val expected = error.isExpectedSpeedFailure()
            if (expected) {
                logger.warn { "speedtest: download failed (${error::class.simpleName})" }
            } else {
                logger.error(error) { "speedtest: download failed unexpectedly" }
            }
            SpeedResult.Failed(error.message ?: error::class.simpleName)
        }
    }

    // `prepareGet().execute` keeps the body streaming: `client.get()` finished the
    // whole body before the timer started, which is how a slow link reported
    // gigabytes per second.
    private suspend fun measureOrFail(url: String, client: HttpClient): SpeedResult =
        client.prepareGet(url).execute { response -> measureBody(response) }

    private suspend fun measureBody(response: HttpResponse): SpeedResult {
        response.validationFailure()?.let { return it }
        val channel = response.bodyAsChannel()
        val buffer = ByteBuffer.allocate(config.bufferBytes)
        return try {
            val measured = if (warmup(channel, buffer)) measureWindow(channel, buffer) else null
            if (measured == null || measured.first <= 0 || measured.second <= 0) {
                val detail = if (measured == null) "response ended during warm-up" else "empty response"
                logger.warn { "speedtest: $detail" }
                SpeedResult.Failed(detail)
            } else {
                val (measuredBytes, elapsedNanos) = measured
                val millis = (elapsedNanos / NANOS_PER_MILLI).coerceAtLeast(1)
                SpeedResult.Measured(
                    bytesPerSecond = measuredBytes * NANOS_PER_SECOND / elapsedNanos,
                    bytes = measuredBytes,
                    millis = millis,
                )
            }
        } finally {
            channel.cancel(null)
        }
    }

    private fun HttpResponse.validationFailure(): SpeedResult.Failed? {
        val contentType = headers[HttpHeaders.ContentType].orEmpty().lowercase()
        val contentLength = headers[HttpHeaders.ContentLength]?.toLongOrNull()
        val detail = when {
            status.value !in SUCCESS_MIN..SUCCESS_MAX -> "HTTP ${status.value}"

            contentType.startsWith("text/html") || contentType.startsWith("application/xhtml") ->
                "not a file: $contentType"

            contentLength != null && contentLength < config.minTargetBytes ->
                "target too small: $contentLength bytes"

            else -> null
        } ?: return null
        logger.warn { "speedtest: target rejected: $detail" }
        return SpeedResult.Failed(detail)
    }

    private suspend fun warmup(channel: ByteReadChannel, buffer: ByteBuffer): Boolean {
        val startedAt = System.nanoTime()
        val deadline = startedAt + config.warmupMillis * NANOS_PER_MILLI
        var warmupRead = 0L
        while (warmupRead < config.warmupBytes && System.nanoTime() < deadline) {
            buffer.clear()
            val read = channel.readAvailable(buffer)
            if (read <= 0) return false
            warmupRead += read
        }
        return true
    }

    private suspend fun measureWindow(channel: ByteReadChannel, buffer: ByteBuffer): Pair<Long, Long> {
        val startedAt = System.nanoTime()
        val deadline = startedAt + config.measureWindowMillis * NANOS_PER_MILLI
        var measuredBytes = 0L
        while (measuredBytes < config.maxMeasuredBytes && System.nanoTime() < deadline) {
            buffer.clear()
            val remaining = config.maxMeasuredBytes - measuredBytes
            if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
            val read = channel.readAvailable(buffer)
            if (read <= 0) break
            measuredBytes += read
        }
        return measuredBytes to (System.nanoTime() - startedAt)
    }

    companion object {
        /** Ramp-up allowance: a fast link hits the byte cap first, a slow one the clock. */
        const val WARMUP_MILLIS = 500L

        /** Must stay below [MIN_TARGET_BYTES], or the smallest accepted target ends in warm-up. */
        const val WARMUP_BYTES = 1L * 1024 * 1024

        /** Measure window millis. */
        const val MEASURE_WINDOW_MILLIS = 5_000L

        /** Max measured bytes. */
        const val MAX_MEASURED_BYTES = 32L * 1024 * 1024

        /** A shorter object cannot carry a meaningful measurement. */
        const val MIN_TARGET_BYTES = 2L * 1024 * 1024

        /** Buffer bytes. */
        const val BUFFER_BYTES = 64 * 1024
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val SUCCESS_MIN = 200
        private const val SUCCESS_MAX = 299
    }
}

private fun Throwable.isExpectedSpeedFailure(): Boolean = this is IOException ||
    this is HttpRequestTimeoutException ||
    this is ConnectTimeoutException ||
    this is SocketTimeoutException ||
    this is ClientRequestException ||
    this is ServerResponseException
