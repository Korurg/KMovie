package com.github.korurg.feature.speedtest

import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.shared.speed.SpeedResult
import kotlin.math.roundToInt

/** The limit a successful measurement proposes, kept inside the configurable range. */
fun speedLimitFromMeasurement(result: SpeedResult): Int? = when (result) {
    is SpeedResult.Measured ->
        result.megabitsPerSecond
            .roundToInt()
            .coerceIn(
                RecommendationConfig.MIN_DOWNLOAD_SPEED_MBPS,
                RecommendationConfig.MAX_DOWNLOAD_SPEED_MBPS,
            )

    is SpeedResult.Failed -> null
}
