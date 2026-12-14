package com.github.korurg.feature.proxy.ui

import java.util.Locale

/** A loopback proxy connects in well under a millisecond; "0 ms" would read as broken. */
internal fun formatLatency(millis: Long): String = if (millis < 1) "<1 ms" else "$millis ms"

/** Megabytes per second, always in MB/s: a measurement, not a size label. */
internal fun formatMegabytesPerSecond(bytesPerSecond: Long): String = String.format(Locale.ROOT, "%.1f", bytesPerSecond / 1024.0 / 1024.0)

internal fun formatMegabytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)

internal const val DEFAULT_HTTP_PROXY_PORT = 8080
