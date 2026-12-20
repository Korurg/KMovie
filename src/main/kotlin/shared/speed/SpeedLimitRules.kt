package com.github.korurg.shared.speed

import kotlin.math.roundToInt

/** The limit a successful measurement proposes, kept inside the configurable range. */
fun speedLimitFromMeasurement(result: SpeedResult): Int? = when (result) {
    is SpeedResult.Measured ->
        result.megabitsPerSecond
            .roundToInt()
            .coerceIn(MIN_DOWNLOAD_SPEED_MBPS, MAX_DOWNLOAD_SPEED_MBPS)

    is SpeedResult.Failed -> null
}
