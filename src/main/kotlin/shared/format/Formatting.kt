package com.github.korurg.shared.format

import java.util.Locale

private val SIZE_UNITS = listOf("B", "KiB", "MiB", "GiB", "TiB", "PiB")
private const val BYTES_PER_KIB = 1024.0

/** `1.5 GiB`, `840 MiB` — binary units, same as TorrServer. */
fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    var size = bytes.toDouble()
    var unit = 0
    while (size >= BYTES_PER_KIB && unit < SIZE_UNITS.lastIndex) {
        size /= BYTES_PER_KIB
        unit++
    }
    return String.format(Locale.ROOT, "%.1f %s", size, SIZE_UNITS[unit])
}

/** Speed in bytes per second; zero renders as `0`. */
fun formatSpeed(bytesPerSecond: Double): String =
    if (bytesPerSecond < 1) "0" else formatSize(bytesPerSecond.toLong()) + "/s"

/** `1:42:19` or `42:19`. */
fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        "$m:${s.toString().padStart(2, '0')}"
    }
}
