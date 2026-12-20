package com.github.korurg.feature.proxy.domain

/** Initial values of the proxy settings screen. */
data class ProxySettingsSnapshot(
    /** Routing mode. */
    val mode: ProxyModeOption,
    /** Configured servers in priority order. */
    val servers: List<ProxyServerUi>,
    /** Exclusion patterns, one per line. */
    val exclusions: String,
    /** Learned routes. */
    val learned: List<HostPreference>,
)
