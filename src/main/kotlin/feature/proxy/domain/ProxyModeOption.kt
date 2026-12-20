package com.github.korurg.feature.proxy.domain

/** Routing mode shown and edited by the proxy settings screen. */
enum class ProxyModeOption {
    /** Never use a proxy. */
    DIRECT_ONLY,

    /** Direct when it is known to work, otherwise a proxy. */
    AUTO,

    /** A proxy first, direct only as a fallback. */
    PROXY_PREFERRED,
}
