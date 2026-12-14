package com.github.korurg.feature.proxy

import com.github.korurg.configuration.model.ProxyServer
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * The `java.net.Proxy` for a configured server.
 *
 * [ProxyServer.type] keeps its unknown-value tolerance: anything but `SOCKS5` is an HTTP
 * proxy, so a config written by a newer version still loads.
 */
fun ProxyServer.toJavaProxy(): Proxy = Proxy(
    if (isSocks) Proxy.Type.SOCKS else Proxy.Type.HTTP,
    InetSocketAddress(host.trim(), port),
)
