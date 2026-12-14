package com.github.korurg.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.domain.Route
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The checks the settings screen offers.
 *
 * Three kinds stay deliberately different:
 *  - [checkAll] answers "can the service be opened at all, and through which route";
 *  - [ping] is a TCP round trip to the proxy — the honest equivalent of "ping", which
 *    would need raw ICMP and root;
 *  - [speed] downloads a real asset through a real route, so the number means what the app
 *    will actually get rather than a synthetic test-file figure.
 *
 * All of it works on pinned clients from [HttpClientFactory]: a measurement must not be
 * silently rerouted by the learned order, or it would measure the wrong route.
 */
class ProxyHealthService(
    private val configuration: ConfigurationService,
    private val factory: HttpClientFactory,
    private val router: ProxyRouter,
) {
    /** The addresses the panel lists, derived from the live config on every call. */
    fun targets(): List<ProbeTarget> = ProbeTargets.from(
        tmdb = configuration.appConfig.tmdbConfig,
        jackettUrls = jackettUrls(),
        torrServerPort = configuration.appConfig.torrServerConfig.port,
    )

    fun servers(): List<ProxyServer> = router.servers()

    /** Runs every target directly and through every proxy. */
    suspend fun checkAll(): List<AddressHealth> = withContext(Dispatchers.IO) {
        targets().map { target -> check(target) }
    }

    suspend fun check(target: ProbeTarget): AddressHealth = withContext(Dispatchers.IO) {
        val direct = probe(target, route = null)
        val viaProxy = if (target.local || router.directRule(target.host).isDirect) {
            emptyMap()
        } else {
            servers().associate { server -> server.id to probe(target, Route(server)) }
        }
        AddressHealth(target, direct, viaProxy)
    }

    /** Opens [target] through an explicit route; `null` means direct. */
    suspend fun probe(target: ProbeTarget, route: Route?): Reachability = withContext(Dispatchers.IO) {
        if (target.url.isBlank()) return@withContext Reachability.NotConfigured
        val startedAt = System.currentTimeMillis()
        val client = factory.forRoute(route, expectSuccess = false)
        runCatching { client.get(target.url) }
            .fold(
                onSuccess = { Reachability.Reachable(System.currentTimeMillis() - startedAt) },
                onFailure = { Reachability.Unreachable(mask(it)) },
            )
    }

    /**
     * TCP connect time to the proxy, three tries, best one wins.
     *
     * The timer starts after name resolution: a numeric address costs nothing, but a proxy
     * given by name would otherwise report a "ping" that mixes DNS time with the connect
     * and comes out as 0 ms when the stack is fast or the name was already cached.
     */
    suspend fun ping(server: ProxyServer): Reachability = withContext(Dispatchers.IO) {
        val address = runCatching { InetSocketAddress(server.host, server.port) }.getOrNull()
            ?: return@withContext Reachability.Unreachable("bad address")
        val samples = (1..PING_ATTEMPTS).mapNotNull {
            // A failed attempt is not timing information; measuring a refused connect would
            // report a suspiciously good 0 ms instead of a failure.
            runCatching {
                Socket().use { socket ->
                    val startedAt = System.nanoTime()
                    socket.connect(address, PING_TIMEOUT_MILLIS)
                    (System.nanoTime() - startedAt) / 1_000_000
                }
            }.getOrNull()
        }
        if (samples.isEmpty()) {
            Reachability.Unreachable("connect failed")
        } else {
            Reachability.Reachable(samples.min())
        }
    }

    /**
     * Downloads a real poster through [route]. The cap keeps a fast proxy cheap and a slow
     * one still finishes inside the timeout.
     */
    suspend fun speed(route: Route?): SpeedResult = withContext(Dispatchers.IO) {
        val url = SpeedTarget.URL
        // A 404 page is not a measurement: the status is checked before any byte is timed.
        val client = factory.forRoute(route, expectSuccess = false)
        runCatching {
            val response = client.get(url)
            if (response.status.value !in 200..299) {
                return@runCatching SpeedResult.Failed("HTTP ${response.status.value}")
            }
            val channel = response.bodyAsChannel()
            val buffer = java.nio.ByteBuffer.allocate(BUFFER_BYTES)
            var total = 0L
            val startedAt = System.currentTimeMillis()
            val deadline = startedAt + SPEED_TIMEOUT_MILLIS
            try {
                while (total < SPEED_CAP_BYTES && System.currentTimeMillis() < deadline) {
                    buffer.clear()
                    val read = channel.readAvailable(buffer)
                    if (read <= 0) break
                    total += read
                }
            } finally {
                channel.cancel(null)
            }
            val millis = (System.currentTimeMillis() - startedAt).coerceAtLeast(1)
            if (total <= 0) {
                SpeedResult.Failed("empty response")
            } else {
                SpeedResult.Measured(total * 1000 / millis, total, millis)
            }
        }.getOrElse { SpeedResult.Failed(mask(it)) }
    }

    private fun jackettUrls(): List<String> = configuration.appConfig.jackettConfig.remoteJackettInstances
        .map { it.url }

    /** A transport message may quote a URL, never a password, but masking is cheap. */
    private fun mask(error: Throwable): String? {
        val secrets = servers().map { it.password }.toTypedArray()
        return error.message?.let { message ->
            secrets.filter { it.isNotBlank() }.fold(message) { text, secret ->
                text.replace(secret, MASK)
            }
        } ?: error::class.simpleName
    }

    companion object {
        const val PING_ATTEMPTS = 3
        const val PING_TIMEOUT_MILLIS = 3_000
        const val SPEED_CAP_BYTES = 4L * 1024 * 1024
        const val SPEED_TIMEOUT_MILLIS = 20_000L
        private const val BUFFER_BYTES = 16 * 1024
        private const val MASK = "***"
    }
}
