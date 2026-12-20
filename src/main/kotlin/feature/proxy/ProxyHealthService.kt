package com.github.korurg.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.domain.AddressHealth
import com.github.korurg.feature.proxy.domain.ProbeTarget
import com.github.korurg.feature.proxy.domain.ProbeTargets
import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.ProxySpeedTarget
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.SpeedResult
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

private val logger = KotlinLogging.logger {}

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
    private val speedMeter: DownloadSpeedMeter = DownloadSpeedMeter(),
    private val speedTarget: () -> String = { ProxySpeedTarget.URL },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The addresses the panel lists, derived from the live config on every call. */
    fun targets(): List<ProbeTarget> = ProbeTargets.from(
        tmdbEnabled = configuration.appConfig.tmdbConfig.enabled,
        jackettUrls = jackettUrls(),
        torrServerPort = configuration.appConfig.torrServerConfig.port,
    )

    fun servers(): List<ProxyServerSpec> = router.servers()

    /** Runs every target directly and through every proxy. */
    suspend fun checkAll(): List<AddressHealth> = withContext(ioDispatcher) {
        targets().map { target -> check(target) }
    }

    suspend fun check(target: ProbeTarget): AddressHealth = withContext(ioDispatcher) {
        val direct = probe(target, route = null)
        val viaProxy = if (target.local || router.directRule(target.host).isDirect) {
            emptyMap()
        } else {
            servers().associate { server -> server.id to probe(target, Route(server)) }
        }
        AddressHealth(target, direct, viaProxy)
    }

    /** Opens [target] through an explicit route; `null` means direct. */
    suspend fun probe(target: ProbeTarget, route: Route?): Reachability = withContext(ioDispatcher) {
        if (target.url.isBlank()) return@withContext Reachability.NotConfigured
        val startedAt = System.currentTimeMillis()
        val client = factory.forRoute(route, expectSuccess = false)
        runCatchingCancellable { client.get(target.url) }
            .fold(
                onSuccess = { Reachability.Reachable(System.currentTimeMillis() - startedAt) },
                onFailure = { error ->
                    val detail = mask(error)
                    if (error.isExpectedProxyFailure()) {
                        logger.debug { "proxy: ${routeLabel(route)} probe for ${target.host} failed: $detail" }
                    } else {
                        logger.error(error) {
                            "proxy: ${routeLabel(route)} probe for ${target.host} failed unexpectedly"
                        }
                    }
                    Reachability.Unreachable(detail)
                },
            )
    }

    /**
     * TCP connect time to the proxy, three tries, best one wins.
     *
     * The timer starts after name resolution: a numeric address costs nothing, but a proxy
     * given by name would otherwise report a "ping" that mixes DNS time with the connect
     * and comes out as 0 ms when the stack is fast or the name was already cached.
     */
    suspend fun ping(server: ProxyServerSpec): Reachability = withContext(ioDispatcher) {
        val address = runCatching { InetSocketAddress(server.host, server.port) }
            .onFailure {
                logger.warn(it) { "proxy: invalid address ${server.host}:${server.port} for ${server.displayName}" }
            }
            .getOrNull()
            ?: return@withContext Reachability.Unreachable("bad address")
        val samples = (1..PING_ATTEMPTS).mapNotNull { attempt ->
            // A failed attempt is not timing information; measuring a refused connect would
            // report a suspiciously good 0 ms instead of a failure.
            runCatching {
                Socket().use { socket ->
                    val startedAt = System.nanoTime()
                    socket.connect(address, PING_TIMEOUT_MILLIS)
                    (System.nanoTime() - startedAt) / 1_000_000
                }
            }.onFailure { error ->
                logger.debug(error) { "proxy: ping attempt $attempt to ${server.displayName} failed" }
            }.getOrNull()
        }
        if (samples.isEmpty()) {
            logger.warn { "proxy: ping failed for ${server.displayName} at ${server.host}:${server.port}" }
            Reachability.Unreachable("connect failed")
        } else {
            Reachability.Reachable(samples.min())
        }
    }

    /**
     * Measures the proxy route against a neutral target with the shared meter.
     *
     * The target is [ProxySpeedTarget], not the internet speed-test URL from the
     * recommendation settings: that one may be a Russian file and must not receive
     * proxy-check traffic. No silent Cloudflare fallback happens if a URL is blank —
     * the proxy target is a single explicit constant.
     */
    suspend fun speed(route: Route?): SpeedResult = withContext(ioDispatcher) {
        val client = factory.forRoute(route, expectSuccess = false)
        when (val result = speedMeter.measure(speedTarget(), client)) {
            is SpeedResult.Measured -> result

            is SpeedResult.Failed -> {
                val detail = mask(result.detail)
                logger.warn { "proxy: ${routeLabel(route)} speed test failed: $detail" }
                SpeedResult.Failed(detail)
            }
        }
    }

    /** Only remote connections take part in proxy checks; Docker ones are local and lazy. */
    private fun jackettUrls(): List<String> = configuration.appConfig.jackettConfig.normalized().ordered
        .filterIsInstance<RemoteJackettInstance>()
        .map { it.url }
        .filter { it.isNotBlank() }
        .distinct()

    /** A transport message may quote a URL, never a password, but masking is cheap. */
    private fun mask(error: Throwable): String? = mask(error.message) ?: error::class.simpleName

    private fun mask(text: String?): String? {
        if (text == null) return null
        val secrets = servers().map { it.password }.filter { it.isNotBlank() }
        return secrets.fold(text) { current, secret -> current.replace(secret, MASK) }
    }

    companion object {
        /** Ping attempts. */
        const val PING_ATTEMPTS = 3

        /** Ping timeout millis. */
        const val PING_TIMEOUT_MILLIS = 3_000
        private const val MASK = "***"
    }
}

private fun routeLabel(route: Route?): String = route?.proxy?.let { "proxy ${it.displayName}" } ?: "direct"

private fun Throwable.isExpectedProxyFailure(): Boolean = this is IOException ||
    this is HttpRequestTimeoutException ||
    this is ConnectTimeoutException ||
    this is SocketTimeoutException
