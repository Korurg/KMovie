package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.client.toSpec
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.proxy.domain.RouteOutcome
import com.github.korurg.feature.proxy.domain.RouteSuccess
import com.github.korurg.shared.serialization.AppJson
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The order the router hands to OkHttp, and what it learns from the answers.
 *
 * The interesting promise is AUTO: a configured proxy must not slow down a host that works
 * directly, but it must still be used the moment direct stops working.
 */
class RouteLearningStoreTest {

    private val directory = Files.createTempDirectory("kmovie-proxy")
    private val statePath = directory.resolve(RouteLearningStore.STATE_FILE_NAME)
    private val json = AppJson.cache

    private val first = ProxyServer(id = "p1", host = "proxy1.example", port = 8080)
    private val second = ProxyServer(id = "p2", host = "proxy2.example", port = 1080)

    private var config = ProxyConfig()

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun store(clock: () -> Long = { 1_000L }, ttl: Long = RouteLearningStore.TTL_MILLIS) = RouteLearningStore(
        config = { config },
        classifier = { HostClassifier(config.excludePatterns) },
        statePath = statePath,
        json = json,
        clock = clock,
        ttlMillis = ttl,
    )

    @Test
    fun `direct only mode never offers a proxy`() {
        config = ProxyConfig(mode = ProxyMode.DIRECT_ONLY, servers = listOf(first))

        assertEquals(listOf(Route(null)), store().routeOrder("api.themoviedb.org"))
    }

    @Test
    fun `auto starts direct while nothing is known`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first, second))

        val routes = store().routeOrder("api.themoviedb.org")

        assertEquals(listOf(null, first.toSpec(), second.toSpec()), routes.map { it.proxy })
        assertNull(routes.first().proxy, "an unknown host must start direct")
    }

    @Test
    fun `a learned direct answer keeps the proxies as fallback`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store()

        store.record(outcome("api.themoviedb.org", RouteSuccess(Route(null), 12)))
        val routes = store.routeOrder("api.themoviedb.org")

        assertEquals(listOf(null, first.toSpec()), routes.map { it.proxy })
    }

    @Test
    fun `a learned proxy answer comes first`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first, second))
        val store = store()

        store.record(outcome("image.tmdb.org", RouteSuccess(Route(second.toSpec()), 30)))
        val routes = store.routeOrder("image.tmdb.org")

        // The proxy that answered goes first, the rest follow, direct stays last.
        assertEquals(listOf(second.toSpec(), first.toSpec(), null), routes.map { it.proxy })
    }

    @Test
    fun `a local host is never recorded, even when it answers`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store()

        store.record(outcome("127.0.0.1", RouteSuccess(Route(null), 3)))

        assertTrue(store.visible().isEmpty(), "a direct-only host is not a learned route")
    }

    @Test
    fun `a total failure forgets what was learned`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store()
        store.record(outcome("api.themoviedb.org", RouteSuccess(Route(first.toSpec()), 5)))

        store.record(RouteOutcome("api.themoviedb.org", listOf(Route(first.toSpec()), Route(null)), null))

        assertNull(store.routeOrder("api.themoviedb.org").firstOrNull()?.proxy)
        assertTrue(store.visible().isEmpty())
    }

    @Test
    fun `a local host never learns a proxy`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store()

        assertEquals(listOf(Route(null)), store.routeOrder("127.0.0.1"))
        assertEquals(listOf(Route(null)), store.routeOrder("localhost"))
    }

    @Test
    fun `proxy preferred puts every proxy before direct`() {
        config = ProxyConfig(mode = ProxyMode.PROXY_PREFERRED, servers = listOf(first, second))

        assertEquals(
            listOf(first.toSpec(), second.toSpec(), null),
            store().routeOrder("api.themoviedb.org").map { it.proxy },
        )
    }

    @Test
    fun `a deleted proxy is not a route`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first, second))
        val store = store()
        store.record(outcome("image.tmdb.org", RouteSuccess(Route(second.toSpec()), 5)))

        config = config.copy(servers = listOf(first))

        assertEquals(listOf(null, first.toSpec()), store.routeOrder("image.tmdb.org").map { it.proxy })
    }

    @Test
    fun `learning expires after the ttl`() {
        var now = 1_000L
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store(clock = { now }, ttl = 100)

        store.record(outcome("api.themoviedb.org", RouteSuccess(Route(first.toSpec()), 5)))
        assertEquals(first.toSpec(), store.routeOrder("api.themoviedb.org").first().proxy)

        now += 101

        assertNull(store.routeOrder("api.themoviedb.org").first().proxy)
    }

    @Test
    fun `learning survives a restart`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        store().record(outcome("api.themoviedb.org", RouteSuccess(Route(first.toSpec()), 5)))

        val reloaded = store()
        assertEquals(first.toSpec(), reloaded.routeOrder("api.themoviedb.org").first().proxy)
    }

    @Test
    fun `a host that answers nothing at all is not recorded as direct`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(first))
        val store = store()

        store.record(RouteOutcome("api.themoviedb.org", listOf(Route(first.toSpec())), null))

        // Nothing answered, so assuming direct would be a lie; the default order stands.
        assertNull(store.visible().firstOrNull())
        assertNull(store.routeOrder("api.themoviedb.org").first().proxy)
    }

    @Test
    fun `a disabled proxy is not offered`() {
        config = ProxyConfig(
            mode = ProxyMode.PROXY_PREFERRED,
            servers = listOf(first, second.copy(enabled = false)),
        )

        assertEquals(listOf(first.toSpec(), null), store().routeOrder("api.themoviedb.org").map { it.proxy })
    }

    @Test
    fun `an unreachable proxy list falls back to direct`() {
        config = ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(ProxyServer(id = "bad", host = "", port = 0)))

        assertEquals(listOf(Route(null)), store().routeOrder("api.themoviedb.org"))
    }

    private fun outcome(host: String, success: RouteSuccess) = RouteOutcome(host, listOf(success.route), success)
}
