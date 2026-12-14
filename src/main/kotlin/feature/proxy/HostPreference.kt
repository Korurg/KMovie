package com.github.korurg.feature.proxy

/** A learned route, as the settings screen shows it. */
data class HostPreference(val host: String, val learning: RouteLearning, val proxyLabel: String?)
