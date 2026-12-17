package com.github.korurg.shared.speed

import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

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
    private val warmupMillis: Long = WARMUP_MILLIS,
    private val warmupBytes: Long = WARMUP_BYTES,
    private val measureWindowMillis: Long = MEASURE_WINDOW_MILLIS,
    private val maxMeasuredBytes: Long = MAX_MEASURED_BYTES,
    private val minTargetBytes: Long = MIN_TARGET_BYTES,
    private val bufferBytes: Int = BUFFER_BYTES,
) {

    suspend fun measure(url: String, client: HttpClient): SpeedResult = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext SpeedResult.Failed("empty URL")
        try {
            measureOrFail(url, client)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpeedResult.Failed(e.message ?: e::class.simpleName)
        }
    }

    // `prepareGet().execute` keeps the body streaming: `client.get()` finished the
    // whole body before the timer started, which is how a slow link reported
    // gigabytes per second.
    private suspend fun measureOrFail(url: String, client: HttpClient): SpeedResult =
        client.prepareGet(url).execute { response -> response.measureBody() }

    private suspend fun HttpResponse.measureBody(): SpeedResult {
        if (status.value !in 200..299) {
            return SpeedResult.Failed("HTTP ${status.value}")
        }
        val contentType = headers[HttpHeaders.ContentType].orEmpty().lowercase()
        if (contentType.startsWith("text/html") || contentType.startsWith("application/xhtml")) {
            return SpeedResult.Failed("not a file: $contentType")
        }
        val contentLength = headers[HttpHeaders.ContentLength]?.toLongOrNull()
        if (contentLength != null && contentLength < minTargetBytes) {
            return SpeedResult.Failed("target too small: $contentLength bytes")
        }

        val channel = bodyAsChannel()
        val buffer = ByteBuffer.allocate(bufferBytes)
        return try {
            val warmupStartedAt = System.nanoTime()
            val warmupDeadline = warmupStartedAt + warmupMillis * NANOS_PER_MILLI
            var warmupRead = 0L
            while (warmupRead < warmupBytes && System.nanoTime() < warmupDeadline) {
                buffer.clear()
                val read = channel.readAvailable(buffer)
                if (read <= 0) return SpeedResult.Failed("response ended during warm-up")
                warmupRead += read
            }

            val measureStartedAt = System.nanoTime()
            val measureDeadline = measureStartedAt + measureWindowMillis * NANOS_PER_MILLI
            var measuredBytes = 0L
            while (measuredBytes < maxMeasuredBytes && System.nanoTime() < measureDeadline) {
                buffer.clear()
                val remaining = maxMeasuredBytes - measuredBytes
                if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
                val read = channel.readAvailable(buffer)
                if (read <= 0) break
                measuredBytes += read
            }
            val elapsedNanos = System.nanoTime() - measureStartedAt
            if (measuredBytes <= 0 || elapsedNanos <= 0) {
                return SpeedResult.Failed("empty response")
            }
            val millis = (elapsedNanos / NANOS_PER_MILLI).coerceAtLeast(1)
            SpeedResult.Measured(
                bytesPerSecond = measuredBytes * NANOS_PER_SECOND / elapsedNanos,
                bytes = measuredBytes,
                millis = millis,
            )
        } finally {
            channel.cancel(null)
        }
    }

    companion object {
        /** Ramp-up allowance: a fast link hits the byte cap first, a slow one the clock. */
        const val WARMUP_MILLIS = 500L

        /** Must stay below [MIN_TARGET_BYTES], or the smallest accepted target ends in warm-up. */
        const val WARMUP_BYTES = 1L * 1024 * 1024
        const val MEASURE_WINDOW_MILLIS = 5_000L
        const val MAX_MEASURED_BYTES = 32L * 1024 * 1024

        /** A shorter object cannot carry a meaningful measurement. */
        const val MIN_TARGET_BYTES = 2L * 1024 * 1024
        private const val BUFFER_BYTES = 64 * 1024
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val NANOS_PER_SECOND = 1_000_000_000L
    }
}
