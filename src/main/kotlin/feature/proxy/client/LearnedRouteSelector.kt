package com.github.korurg.feature.proxy.client

import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.toJavaProxy
import io.github.oshai.kotlinlogging.KotlinLogging
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

private val logger = KotlinLogging.logger {}

/**
 * Feeds OkHttp the route order for the host being requested.
 *
 * Ktor cannot change a proxy per request and rebuilding an [io.ktor.client.HttpClient] on
 * every config save would leak engines, so the engine keeps one selector: OkHttp asks it
 * per request and tries the returned proxies in order until one connection succeeds. That
 * is exactly the failover the feature needs, done by the transport instead of by hand.
 *
 * Returning our own selector also means the JVM-wide `ProxySelector` is never consulted, so
 * "direct" is genuinely direct even when the user started the app with `-Dhttps.proxyHost`.
 */
class LearnedRouteSelector(private val router: ProxyRouter) : ProxySelector() {

    override fun select(uri: URI?): MutableList<Proxy> {
        val host = uri?.host ?: return mutableListOf(Proxy.NO_PROXY)
        val routes: List<Route> = runCatching { router.routes(host) }
            .onFailure { logger.error(it) { "proxy: cannot select routes for $host, falling back to direct" } }
            .getOrElse { listOf(Route(null)) }
        return routes.map { it.proxy?.toJavaProxy() ?: Proxy.NO_PROXY }.toMutableList()
    }

    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
        // The outcome is recorded from the OkHttp event listener, which knows which proxy
        // was in use; this callback reports only the address.
    }
}
