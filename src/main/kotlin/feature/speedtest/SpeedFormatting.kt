package com.github.korurg.feature.speedtest

import java.util.Locale

fun formatMegabitsPerSecond(megabitsPerSecond: Double): String = String.format(Locale.ROOT, "%.1f", megabitsPerSecond)

fun formatSpeedSampleMegabytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f", bytes / 1024.0 / 1024.0)

fun formatSpeedSampleSeconds(millis: Long): String = String.format(Locale.ROOT, "%.1f", millis / 1000.0)
