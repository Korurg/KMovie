package com.github.korurg.feature.proxy.ui

/** A loopback proxy connects in well under a millisecond; "0 ms" would read as broken. */
internal fun formatLatency(millis: Long): String = if (millis < 1) "<1 ms" else "$millis ms"

internal const val DEFAULT_HTTP_PROXY_PORT = 8080
