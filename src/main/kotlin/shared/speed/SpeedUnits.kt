package com.github.korurg.shared.speed

/**
 * One unit system for every speed in the app: megabits per second, decimal.
 *
 * 1 Mbit/s = 1_000_000 bits/s and 1 MB/s = 8 Mbit/s, matching what ISPs and the
 * speed-limit setting call "70 Mbps". Storage sizes use bytes; conversions happen here
 * so the UI, the scorer and the speed test cannot drift apart.
 */
object SpeedUnits {
    /** Bits per byte. */
    const val BITS_PER_BYTE = 8.0

    /** Bits per megabit. */
    const val BITS_PER_MEGABIT = 1_000_000.0

    /** Bytes per megabyte. */
    const val BYTES_PER_MEGABYTE = 1_000_000.0

    /** Bytes per second -> megabits per second. */
    fun megabitsPerSecond(bytesPerSecond: Long): Double = bytesPerSecond * BITS_PER_BYTE / BITS_PER_MEGABIT

    /** A size in bytes -> megabits (not per second). */
    fun megabitsFromBytes(bytes: Long): Double = bytes * BITS_PER_BYTE / BITS_PER_MEGABIT

    /** Required average bitrate of a file: megabytes per second of data, in Mbps. */
    fun bitrateMegabitsPerSecond(sizeBytes: Long, seconds: Long): Double? {
        if (sizeBytes <= 0 || seconds <= 0) return null
        return megabitsFromBytes(sizeBytes) / seconds
    }

    /** A sample size in bytes -> decimal megabytes, for the "downloaded N MB" detail. */
    fun megabytes(bytes: Long): Double = bytes / BYTES_PER_MEGABYTE
}
