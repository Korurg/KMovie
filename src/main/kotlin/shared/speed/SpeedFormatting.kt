package com.github.korurg.shared.speed

import java.util.Locale

/** Formats Mbps with one decimal; the caller supplies the unit label. */
fun formatMegabitsPerSecond(megabitsPerSecond: Double): String = String.format(Locale.ROOT, "%.1f", megabitsPerSecond)

/** Decimal megabytes of a speed-test sample, matching the decimal Mbps definition. */
fun formatSpeedSampleMegabytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f", SpeedUnits.megabytes(bytes))

fun formatSpeedSampleSeconds(millis: Long): String = String.format(Locale.ROOT, "%.1f", millis / MILLIS_PER_SECOND)

private const val MILLIS_PER_SECOND = 1000.0
