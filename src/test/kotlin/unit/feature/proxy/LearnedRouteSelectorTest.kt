package com.github.korurg.unit.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.client.LearnedRouteSelector
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.client.RouteLearningStore
import com.github.korurg.feature.proxy.domain.HostClassifier
import com.github.korurg.shared.serialization.AppJson
import java.net.Proxy
import java.net.URI
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What OkHttp is actually handed for a URL.
 *
 * The selector is the single point where routing becomes transport behaviour, so the order
 * it returns is the whole feature: `NO_PROXY` first means "direct works, keep the proxy as a
 * fallback", a proxy first means "this host needs it".
 */
class LearnedRouteSelectorTest {

    private val directory = Files.createTempDirectory("kmovie-selector")
    private val json = AppJson.file
    private val proxy = ProxyServer(id = "p1", host = "proxy.example", port = 8080)

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun selector(config: ProxyConfig): LearnedRouteSelector {
        val path = directory.resolve("config.json")
        Files.writeString(path, json.encodeToString(AppConfig.serializer(), AppConfig(proxyConfig = config)))
        val configuration = ConfigurationService(json, path)
        val learning = RouteLearningStore(
            config = { configuration.appConfig.proxyConfig },
            classifier = { HostClassifier(configuration.appConfig.proxyConfig.excludePatterns) },
            statePath = directory.resolve(RouteLearningStore.STATE_FILE_NAME),
            json = AppJson.cache,
        )
        return LearnedRouteSelector(ProxyRouter(configuration, learning))
    }

    @Test
    fun `a local host is only ever direct`() {
        val selector = selector(ProxyConfig(mode = ProxyMode.PROXY_PREFERRED, servers = listOf(proxy)))

        val selected = selector.select(URI("https://localhost:9117/api"))

        assertEquals(listOf<Proxy>(Proxy.NO_PROXY), selected)
    }

    @Test
    fun `auto with nothing learned tries direct first and keeps the proxy as fallback`() {
        val selector = selector(ProxyConfig(mode = ProxyMode.AUTO, servers = listOf(proxy)))

        val selected = selector.select(URI("https://api.themoviedb.org/3"))

        assertEquals(listOf<Proxy>(Proxy.NO_PROXY), selected.take(1))
        assertEquals(2, selected.size)
        assertEquals(Proxy.Type.HTTP, selected[1].type())
    }

    @Test
    fun `proxy preferred puts the proxy first and direct last`() {
        val selector = selector(ProxyConfig(mode = ProxyMode.PROXY_PREFERRED, servers = listOf(proxy)))

        val selected = selector.select(URI("https://api.themoviedb.org/3"))

        assertEquals(Proxy.Type.HTTP, selected.first().type())
        assertEquals(Proxy.NO_PROXY, selected.last())
    }

    @Test
    fun `direct only never yields a proxy`() {
        val selector = selector(ProxyConfig(mode = ProxyMode.DIRECT_ONLY, servers = listOf(proxy)))

        assertEquals(listOf<Proxy>(Proxy.NO_PROXY), selector.select(URI("https://api.themoviedb.org/3")))
    }

    @Test
    fun `a socks proxy is reported as socks`() {
        val selector = selector(
            ProxyConfig(
                mode = ProxyMode.PROXY_PREFERRED,
                servers = listOf(proxy.copy(type = ProxyServer.TYPE_SOCKS5)),
            ),
        )

        assertEquals(Proxy.Type.SOCKS, selector.select(URI("https://api.themoviedb.org/3")).first().type())
    }
}
