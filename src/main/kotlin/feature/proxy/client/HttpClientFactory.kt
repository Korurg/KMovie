package com.github.korurg.feature.proxy.client

import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.hostHeaderFor
import com.github.korurg.feature.proxy.domain.toJavaProxy
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.engine.okhttp.OkHttpConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import okhttp3.Dns
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/**
 * Builds the HTTP engines.
 *
 * The route-aware client is built once and never rebuilt: it carries a [LearnedRouteSelector]
 * that reads the live config on every request, so editing proxies takes effect without
 * recreating an engine (each engine owns a dispatcher and a connection pool, and rebuilding
 * them on every keystroke in settings would leak both).
 *
 * Pinned engines — one proxy, or no proxy at all — exist only for explicit checks in
 * settings: a route probe or a speed measurement must not be silently rerouted, because the
 * whole point is to answer "does *this* route work". They are created on demand and cached
 * by route, so a handful of manual checks costs nothing.
 */
class HttpClientFactory(
    private val router: ProxyRouter,
    /**
     * How a host name becomes an address. `null` keeps OkHttp's system resolver; a caller
     * that must pin a name (a test, or a machine whose DNS lies) passes its own.
     */
    private val dns: Dns? = null,
) {

    private val pinned = ConcurrentHashMap<String, HttpClient>()
    private var routedClient: HttpClient? = null

    /**
     * Client whose route is decided per request by the selector: the one the app uses.
     * One instance for the whole process, so no leftover engine can outlive a shutdown.
     */
    @Synchronized
    fun routed(): HttpClient = routedClient ?: build(
        expectSuccess = true,
        configure = {
            config {
                proxySelector(LearnedRouteSelector(router))
                proxyAuthenticator(ProxyCredentialsAuthenticator { router.servers() })
                eventListener(RoutingProxyEventListener({ router.servers() }, router::record))
            }
        },
    ).also { routedClient = it }

    fun direct(expectSuccess: Boolean = true): HttpClient = pinned.computeIfAbsent(key("direct", expectSuccess)) {
        build(expectSuccess = expectSuccess) {
            config { proxy(Proxy.NO_PROXY) }
        }
    }

    // The key includes the type and the login: a client pinned to the old password
    // or protocol must not be reused after the user edits the server. The password
    // is hashed, never written into the key, so it cannot leak through a log line.
    fun via(server: ProxyServerSpec, expectSuccess: Boolean = true): HttpClient {
        val key = key(
            "proxy:${server.id}:${server.type}:${server.host}:${server.port}:${credentialsFingerprint(server)}",
            expectSuccess,
        )
        return pinned.computeIfAbsent(key) {
            build(expectSuccess = expectSuccess) {
                config {
                    proxy(server.toJavaProxy())
                    proxyAuthenticator(ProxyCredentialsAuthenticator { listOf(server) })
                }
            }
        }
    }

    /**
     * Forgets every pinned client, e.g. after the proxy list changed.
     *
     * The routed client is not touched: it reads the config per request. Pinned ones
     * close here, so their connection pools do not pile up for every edited address.
     */
    @Synchronized
    fun invalidatePinned() {
        pinned.values.forEach { client ->
            runCatching { client.close() }
                .onFailure { logger.debug(it) { "proxy: cannot close a pinned HTTP client" } }
        }
        pinned.clear()
    }

    private fun credentialsFingerprint(server: ProxyServerSpec): String =
        "${server.username}:${server.password.hashCode()}"

    fun forRoute(route: Route?, expectSuccess: Boolean = true): HttpClient =
        route?.proxy?.let { via(it, expectSuccess) } ?: direct(expectSuccess)

    /**
     * One engine shape for every client: the same user agent, the same Host header plugin
     * and the same timeouts, so a request through a proxy behaves exactly like a direct one.
     */
    private fun build(expectSuccess: Boolean, configure: OkHttpConfig.() -> Unit): HttpClient {
        val hostHeaderPlugin = createClientPlugin("HostHeaderPlugin") {
            onRequest { request, _ ->
                val url = request.url
                request.headers[HttpHeaders.Host] = hostHeaderFor(url.protocol.name, url.host, url.port)
            }
        }

        return HttpClient(OkHttp) {
            this.expectSuccess = expectSuccess
            install(UserAgent) { agent = USER_AGENT }
            install(HttpTimeout) {
                connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
                socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
                requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
            }
            install(hostHeaderPlugin)
            engine {
                this@HttpClientFactory.dns?.let { this.dns = it }
                configure()
            }
        }
    }

    private fun key(route: String, expectSuccess: Boolean) = "$route|$expectSuccess"

    /** Closes every engine; called from Koin when the graph shuts down. */
    @Synchronized
    fun close() {
        routedClient?.let { client ->
            runCatching { client.close() }
                .onFailure { logger.warn(it) { "proxy: cannot close the routed HTTP client" } }
        }
        routedClient = null
        invalidatePinned()
    }

    companion object {
        /**
         * A browser agent on purpose: the Jackett instances the app talks to sit behind
         * nginx filters that answer 403 to anything that looks like a bot, and an agent
         * with the app name in it (`KMovie/1.0`) is rejected by `jac.red` while the very
         * same request with a browser agent succeeds.
         */
        const val USER_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        /** A proxy that answers nothing must fail the settings check, not hang it. */
        const val CONNECT_TIMEOUT_MILLIS = 10_000L

        /** Socket timeout millis. */
        const val SOCKET_TIMEOUT_MILLIS = 30_000L

        /** Request timeout millis. */
        const val REQUEST_TIMEOUT_MILLIS = 60_000L
    }
}
