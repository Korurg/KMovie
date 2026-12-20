package com.github.korurg.feature.proxy.domain

/** A learned route, as the settings screen shows it. */
data class HostPreference(
    /** Host. */
    val host: String,
    /** Learning. */
    val learning: RouteLearning,
    /** Proxy label. */
    val proxyLabel: String?,
)
