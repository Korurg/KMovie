package com.github.korurg.shared.speed

/** Outcome of a download speed measurement. */
sealed interface SpeedResult {
    /** [bytesPerSecond] is measured on the steady part of a real download. */
    data class Measured(val bytesPerSecond: Long, val bytes: Long, val millis: Long) : SpeedResult {
        val megabitsPerSecond: Double get() = SpeedUnits.megabitsPerSecond(bytesPerSecond)
    }

    data class Failed(val detail: String?) : SpeedResult
}
