package com.github.korurg.feature.proxy

import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.RouteOutcome
import com.github.korurg.feature.proxy.domain.RouteSuccess
import io.github.oshai.kotlinlogging.KotlinLogging
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Protocol
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/**
 * Reports which route answered a request, so the router learns from real traffic instead
 * of from a separate probe.
 *
 * One request may try several routes: OkHttp fails a connection and retries the next one,
 * and every attempt is reported separately. The listener accumulates the attempts of one
 * [Call] and hands the outcome over once, when the call ends.
 */
class RoutingProxyEventListener(
    private val servers: () -> List<ProxyServer>,
    private val onOutcome: (RouteOutcome) -> Unit,
) : EventListener() {

    private class InFlight(val startedAt: Long) {
        val attempts = mutableListOf<Route>()
        var host: String = ""
    }

    private val inFlight = ConcurrentHashMap<Call, InFlight>()

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        state(call).host = call.request().url.host
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        val state = state(call)
        state.host = call.request().url.host
        state.attempts += Route(proxy.toServer(servers()))
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        val state = state(call)
        state.host = call.request().url.host
        state.attempts += Route(proxy.toServer(servers()))
        logger.debug { "proxy: ${describe(proxy, inetSocketAddress)} failed for ${state.host}: $ioe" }
    }

    override fun callEnd(call: Call) = finish(call, succeeded = true)

    override fun callFailed(call: Call, ioe: IOException) = finish(call, succeeded = false)

    /**
     * State for one call. The host is taken from the request rather than from
     * [connectStart], because an event may be the first one seen for a call.
     */
    private fun state(call: Call): InFlight = inFlight.getOrPut(call) {
        InFlight(System.currentTimeMillis()).also { it.host = call.request().url.host }
    }

    private fun finish(call: Call, succeeded: Boolean) {
        val state = inFlight.remove(call) ?: return
        if (state.host.isBlank()) return
        val answered = state.attempts.lastOrNull()?.takeIf { succeeded }
        onOutcome(
            RouteOutcome(
                host = state.host,
                attempted = state.attempts.toList(),
                answered = answered?.let { RouteSuccess(it, System.currentTimeMillis() - state.startedAt) },
            ),
        )
    }

    private fun describe(proxy: Proxy, address: InetSocketAddress): String = when (proxy.type()) {
        Proxy.Type.DIRECT -> "direct"
        else -> proxy.address()?.toString() ?: address.toString()
    }
}

/**
 * Matches the proxy OkHttp reports back to the configured server.
 *
 * A connect event carries the proxy but not its id; host and port identify it. `DIRECT`
 * maps to `null`, which is the direct route, and a proxy that is no longer in the list
 * (a connection opened before the config changed) also falls back to `null`.
 */
internal fun Proxy.toServer(servers: List<ProxyServer>): ProxyServer? {
    if (type() == Proxy.Type.DIRECT) return null
    val address = address() as? InetSocketAddress ?: return null
    return servers.firstOrNull {
        it.port == address.port && it.host.equals(address.hostString, ignoreCase = true)
    }
}
