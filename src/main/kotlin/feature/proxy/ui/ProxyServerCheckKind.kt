package com.github.korurg.feature.proxy.ui

/** The manual check a server editor button starts. */
internal enum class ProxyServerCheckKind {
    /** TCP ping to the proxy. */
    PING,

    /** Speed measurement through the proxy. */
    SPEED,
}
