package com.github.korurg.feature.proxy

/** Outcome of a speed measurement. */
sealed interface SpeedResult {
    /** [bytesPerSecond] is measured on real traffic through the route. */
    data class Measured(val bytesPerSecond: Long, val bytes: Long, val millis: Long) : SpeedResult

    data class Failed(val detail: String?) : SpeedResult
}
