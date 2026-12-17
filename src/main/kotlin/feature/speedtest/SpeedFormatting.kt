package com.github.korurg.feature.speedtest

import java.util.Locale

fun formatMegabitsPerSecond(megabitsPerSecond: Double): String = String.format(Locale.ROOT, "%.1f", megabitsPerSecond)

fun formatSpeedSampleMegabytes(bytes: Long): String =
    String.format(Locale.ROOT, "%.1f", bytes / BYTES_PER_KIB / BYTES_PER_KIB)

fun formatSpeedSampleSeconds(millis: Long): String = String.format(Locale.ROOT, "%.1f", millis / MILLIS_PER_SECOND)

private const val BYTES_PER_KIB = 1024.0
private const val MILLIS_PER_SECOND = 1000.0
