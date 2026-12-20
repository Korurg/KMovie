package com.github.korurg.feature.proxy.domain

import java.net.InetSocketAddress
import java.net.Proxy

/**
 * The `java.net.Proxy` for a configured server.
 *
 * [ProxyServerSpec.type] keeps its unknown-value tolerance: anything but `SOCKS5` is an
 * HTTP proxy, so a config written by a newer version still loads.
 */
fun ProxyServerSpec.toJavaProxy(): Proxy = Proxy(
    if (isSocks) Proxy.Type.SOCKS else Proxy.Type.HTTP,
    InetSocketAddress(host.trim(), port),
)
