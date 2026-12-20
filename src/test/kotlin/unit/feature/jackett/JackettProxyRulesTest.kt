package com.github.korurg.unit.feature.jackett

import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.feature.jackett.domain.JackettProxyRules
import com.github.korurg.feature.jackett.domain.JackettProxySource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Loopback proxies move to the Docker host gateway; other hosts pass through. */
class JackettProxyRulesTest {

    @Test
    fun `localhost and loopback map to the host gateway`() {
        assertEquals("host.docker.internal", JackettProxyRules.translateHost("127.0.0.1"))
        assertEquals("host.docker.internal", JackettProxyRules.translateHost("localhost"))
        assertEquals("host.docker.internal", JackettProxyRules.translateHost("::1"))
        assertEquals("proxy.local", JackettProxyRules.translateHost("proxy.local"))
    }

    @Test
    fun `a configured proxy keeps its protocol and credentials`() {
        val socks =
            ProxyServer(
                id = "p",
                type = ProxyServer.TYPE_SOCKS5,
                host = "127.0.0.1",
                port = 10808,
                username = "u",
                password = "p",
            )

        val config = JackettProxyRules.toConfig(
            JackettProxySource(
                host = socks.host,
                port = socks.port,
                isSocks = socks.isSocks,
                username = socks.username,
                password = socks.password,
            ),
        )

        assertEquals("host.docker.internal", config.host)
        assertEquals(10808, config.port)
        assertTrue(config.socks)
        assertEquals("u", config.username)
        assertEquals("p", config.password)
        assertEquals(JackettProxyConfig.TYPE_SOCKS5, config.type)
    }

    @Test
    fun `an http proxy is not marked as socks`() {
        val http = ProxyServer(id = "p", host = "10.0.0.2", port = 3128)

        assertFalse(
            JackettProxyRules.toConfig(
                JackettProxySource(host = http.host, port = http.port, isSocks = http.isSocks),
            ).socks,
        )
    }

    @Test
    fun `with host networking a loopback proxy stays on 127_0_0_1`() {
        val socks = ProxyServer(id = "p", type = ProxyServer.TYPE_SOCKS5, host = "127.0.0.1", port = 10808)

        assertEquals(
            "127.0.0.1",
            JackettProxyRules.toConfig(
                JackettProxySource(host = socks.host, port = socks.port, isSocks = socks.isSocks),
                hostNetwork = true,
            ).host,
        )
    }

    @Test
    fun `a mixed socks proxy preferred as http keeps a consistent http type`() {
        val socks = ProxyServer(id = "p", type = ProxyServer.TYPE_SOCKS5, host = "127.0.0.1", port = 10808)

        val config = JackettProxyRules.toConfig(
            JackettProxySource(host = socks.host, port = socks.port, isSocks = socks.isSocks),
            hostNetwork = true,
            preferHttp = true,
        )

        assertEquals(JackettProxyConfig.TYPE_HTTP, config.type)
        assertFalse(config.socks)
    }
}
