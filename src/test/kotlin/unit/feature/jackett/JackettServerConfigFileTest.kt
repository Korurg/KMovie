package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.JackettServerConfigFile
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.shared.serialization.AppJson
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** ServerConfig.json is patched in place, keeping every field kmovie does not manage. */
class JackettServerConfigFileTest {

    private val json = AppJson.file
    private val config = JackettServerConfigFile(json)
    private val directory = Files.createTempDirectory("kmovie-jackett-config")
    private val path = directory.resolve("ServerConfig.json")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `the api key is read from the server config`() {
        Files.writeString(path, """{"Port":9117,"APIKey":"secret","FlareSolverrUrl":""}""")

        assertEquals("secret", config.apiKey(path))
    }

    @Test
    fun `patching flaresolverr keeps the api key and other fields`() {
        Files.writeString(
            path,
            """
                {
                  "Port": 9117,
                  "APIKey": "secret",
                  "FlareSolverrUrl": "",
                  "FlareSolverrMaxTimeout": 55000,
                  "AllowExternal": true
                }
            """.trimIndent(),
        )

        config.patchFlareSolverr(path, "http://kmovie-flaresolverr-d1:8191")

        val text = Files.readString(path)
        assertEquals("http://kmovie-flaresolverr-d1:8191", config.flareSolverrUrl(path))
        assertEquals("secret", config.apiKey(path))
        assert(text.contains("AllowExternal")) { "other fields must survive: $text" }
    }

    @Test
    fun `an existing user timeout is kept when patching the url`() {
        Files.writeString(
            path,
            """{"APIKey":"secret","FlareSolverrUrl":"","FlareSolverrMaxTimeout":120000}""",
        )

        config.patchFlareSolverr(path, "http://flaresolverr:8191")

        val text = Files.readString(path)
        assert(text.contains("120000")) { "user timeout must survive: $text" }
    }

    @Test
    fun `a missing file yields no key`() {
        assertEquals(null, config.apiKey(path))
    }

    @Test
    fun `patching a missing file fails instead of silently skipping`() {
        assertFailsWith<IllegalStateException> {
            config.patchFlareSolverr(path, "http://flaresolverr:8191")
        }
    }

    @Test
    fun `patching an empty url clears flaresolverr`() {
        Files.writeString(path, """{"Port":9117,"APIKey":"secret","FlareSolverrUrl":"http://old:8191"}""")

        config.patchFlareSolverr(path, "")

        assertEquals(null, config.flareSolverrUrl(path))
    }

    @Test
    fun `patching a proxy writes jackett fields and keeps the api key`() {
        Files.writeString(path, """{"APIKey":"secret","ProxyType":0,"ProxyUrl":"","ProxyPort":null}""")

        config.patchProxy(
            path,
            JackettProxyConfig(
                host = "host.docker.internal",
                port = 10808,
                type = JackettProxyConfig.TYPE_SOCKS5,
                username = "u",
                password = "p",
            ),
        )

        val written = config.proxy(path)
        assertEquals(
            JackettProxyConfig("host.docker.internal", 10808, JackettProxyConfig.TYPE_SOCKS5, "u", "p"),
            written,
        )
        assertEquals("secret", config.apiKey(path))
    }

    @Test
    fun `disabling the proxy clears the jackett proxy block`() {
        Files.writeString(path, """{"APIKey":"secret","ProxyType":0,"ProxyUrl":"127.0.0.1","ProxyPort":10808}""")

        config.patchProxy(path, null)

        assertEquals(null, config.proxy(path))
        assertEquals("secret", config.apiKey(path))
    }

    @Test
    fun `a disabled proxy type is ignored even when url and port remain`() {
        Files.writeString(path, """{"APIKey":"secret","ProxyType":-1,"ProxyUrl":"127.0.0.1","ProxyPort":10808}""")

        assertEquals(null, config.proxy(path))
    }

    @Test
    fun `socks4 keeps its type instead of looking like http`() {
        Files.writeString(path, """{"APIKey":"secret","ProxyType":1,"ProxyUrl":"127.0.0.1","ProxyPort":10808}""")

        val written = config.proxy(path)
        assertEquals(JackettProxyConfig.TYPE_SOCKS4, written?.type)
        assertEquals(false, written?.socks)
    }

    @Test
    fun `patching an http proxy writes type zero and derives socks false`() {
        Files.writeString(path, """{"APIKey":"secret","ProxyType":2,"ProxyUrl":"127.0.0.1","ProxyPort":10808}""")

        config.patchProxy(
            path,
            JackettProxyConfig(host = "host.docker.internal", port = 10808, type = JackettProxyConfig.TYPE_HTTP),
        )

        assertEquals(JackettProxyConfig.TYPE_HTTP, config.proxy(path)?.type)
        assertEquals(false, config.proxy(path)?.socks)
    }
}
