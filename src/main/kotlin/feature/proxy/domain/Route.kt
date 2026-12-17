package com.github.korurg.feature.proxy.domain

import com.github.korurg.configuration.model.ProxyServer

/**
 * One route an outbound request may take.
 *
 * `proxy == null` means a direct connection, and that is a route of its own rather than an
 * absence of one: [com.github.korurg.feature.proxy.RouteLearningStore] remembers "this host works
 * directly" just as it remembers a working proxy.
 */
data class Route(
    /** Proxy. */
    val proxy: ProxyServer?,
)
