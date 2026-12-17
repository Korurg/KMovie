package com.github.korurg.shared.speed

/** Outcome of a download speed measurement. */
sealed interface SpeedResult {
    /** [bytesPerSecond] is measured on the steady part of a real download. */
    data class Measured(
        val bytesPerSecond: Long,
        /** Bytes. */
        val bytes: Long,
        /** Millis. */
        val millis: Long,
    ) : SpeedResult {
        /** Megabits per second. */
        val megabitsPerSecond: Double get() = SpeedUnits.megabitsPerSecond(bytesPerSecond)
    }

    data class Failed(
        /** Detail message. */
        val detail: String?,
    ) : SpeedResult
}
