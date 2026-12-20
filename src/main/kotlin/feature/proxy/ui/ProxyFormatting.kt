package com.github.korurg.feature.proxy.ui

import com.github.korurg.feature.proxy.domain.ProxyModeOption

/** A loopback proxy connects in well under a millisecond; "0 ms" would read as broken. */
internal fun formatLatency(millis: Long): String = if (millis < 1) "<1 ms" else "$millis ms"

internal fun modeTitleKey(mode: ProxyModeOption): String = when (mode) {
    ProxyModeOption.DIRECT_ONLY -> "proxyModeDirectOnly"
    ProxyModeOption.AUTO -> "proxyModeAuto"
    ProxyModeOption.PROXY_PREFERRED -> "proxyModeProxyPreferred"
}

internal fun modeDescriptionKey(mode: ProxyModeOption): String = when (mode) {
    ProxyModeOption.DIRECT_ONLY -> "proxyModeDirectOnlyDescription"
    ProxyModeOption.AUTO -> "proxyModeAutoDescription"
    ProxyModeOption.PROXY_PREFERRED -> "proxyModeProxyPreferredDescription"
}
