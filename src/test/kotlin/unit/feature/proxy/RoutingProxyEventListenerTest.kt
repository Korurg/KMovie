package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.client.RoutingProxyEventListener
import com.github.korurg.feature.proxy.client.toSpec
import com.github.korurg.feature.proxy.domain.RouteOutcome
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The listener is how routing stops being guesswork: it reports which proxy a real request
 * ended up on, so the router can prefer the one that works.
 *
 * The events are synthesised here — the sequence OkHttp emits (connect start, connect end,
 * call end) is what matters, and it is the same for a real socket and a test.
 */
class RoutingProxyEventListenerTest {

    private val first = ProxyServer(
        id = "p1",
        host = "proxy1.example",
        port = 8080,
    ).toSpec()
    private val second = ProxyServer(
        id = "p2",
        host = "proxy2.example",
        port = 1080,
    ).toSpec()

    @Test
    fun `the proxy that answered is reported by id`() {
        val outcomes = mutableListOf<RouteOutcome>()
        val listener = RoutingProxyEventListener({ listOf(first, second) }, outcomes::add)

        val call = call()
        listener.connected(call, proxy1())
        listener.callEnd(call)

        assertEquals(1, outcomes.size)
        assertEquals("p1", outcomes.single().answered?.route?.proxy?.id)
        assertEquals("api.themoviedb.org", outcomes.single().host)
    }

    @Test
    fun `a failed proxy and a working direct attempt both appear in order`() {
        val outcomes = mutableListOf<RouteOutcome>()
        val listener = RoutingProxyEventListener({ listOf(first) }, outcomes::add)
        val call = call()

        listener.connectStart(call, ADDRESS, proxy1())
        listener.connectFailed(call, ADDRESS, proxy1(), null, IOException("refused"))
        listener.connected(call, Proxy.NO_PROXY)
        listener.callEnd(call)

        val outcome = outcomes.single()
        assertEquals(2, outcome.attempted.size)
        assertEquals("p1", outcome.attempted.first().proxy?.id)
        assertNull(outcome.attempted.last().proxy)
        assertNull(outcome.answered?.route?.proxy, "direct answered")
    }

    @Test
    fun `a completely failed call reports no answer`() {
        val outcomes = mutableListOf<RouteOutcome>()
        val listener = RoutingProxyEventListener({ listOf(first) }, outcomes::add)
        val call = call()

        listener.connectFailed(call, ADDRESS, proxy1(), null, IOException("refused"))
        listener.callFailed(call, IOException("all routes failed"))

        assertNull(outcomes.single().answered)
        assertEquals(1, outcomes.single().attempted.size)
    }

    @Test
    fun `an unknown proxy is reported as direct rather than breaking the record`() {
        val outcomes = mutableListOf<RouteOutcome>()
        val listener = RoutingProxyEventListener({ listOf(first) }, outcomes::add)
        val call = call()
        val unknown = Proxy(Proxy.Type.HTTP, InetSocketAddress("elsewhere.example", 3128))

        listener.connected(call, unknown)
        listener.callEnd(call)

        assertNull(outcomes.single().answered?.route?.proxy)
        assertTrue(outcomes.single().attempted.isNotEmpty())
    }

    /**
     * A real OkHttp call object, never executed: the listener only needs the request URL and
     * an object identity per call.
     */
    private fun call(): Call = OkHttpClient().newCall(
        Request.Builder().url("https://api.themoviedb.org/3").build(),
    )

    private fun proxy1() = Proxy(Proxy.Type.HTTP, InetSocketAddress("proxy1.example", 8080))

    /** The pair of events OkHttp emits for a connection that succeeded. */
    private fun RoutingProxyEventListener.connected(call: Call, proxy: Proxy) {
        connectStart(call, ADDRESS, proxy)
        connectEnd(call, ADDRESS, proxy, Protocol.HTTP_1_1)
    }

    private companion object {
        val ADDRESS = InetSocketAddress("1.2.3.4", 443)
    }
}
