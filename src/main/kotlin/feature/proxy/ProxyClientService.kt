package com.github.korurg.feature.proxy

import com.github.korurg.feature.proxy.client.HttpClientFactory
import io.ktor.client.HttpClient

/**
 * The proxy-aware HTTP transport for other features.
 *
 * Wraps [HttpClientFactory] so callers depend on one proxy service instead of its
 * internal client/selector/router stack.
 */
class ProxyClientService(private val factory: HttpClientFactory) {
    /** A client that never uses a proxy; checks disable `expectSuccess` to inspect failures. */
    fun direct(expectSuccess: Boolean = false): HttpClient = factory.direct(expectSuccess)

    /** The routed client whose route is decided per request. */
    fun routed(): HttpClient = factory.routed()

    /** Forgets pinned engines after the proxy configuration changed. */
    fun invalidatePinned() = factory.invalidatePinned()
}
