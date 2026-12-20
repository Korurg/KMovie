package com.github.korurg.unit.feature.proxy

import com.github.korurg.feature.proxy.domain.hostHeaderFor
import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals

class HostHeaderTest {

    private fun host(url: String): String {
        val parsed = Url(url)
        return hostHeaderFor(parsed.protocol.name, parsed.host, parsed.port)
    }

    @Test
    fun `an https url without an explicit port omits the port`() {
        assertEquals("speed.cloudflare.com", host("https://speed.cloudflare.com/__down"))
        assertEquals("speed.cloudflare.com", host("https://speed.cloudflare.com:443/__down"))
        assertEquals("example.com", host("https://example.com:0/path"))
    }

    @Test
    fun `an http url with an explicit port keeps the port`() {
        assertEquals("localhost:9117", host("http://localhost:9117/api"))
        assertEquals("example.com", host("http://example.com:80/"))
    }
}
