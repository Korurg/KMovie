package com.github.korurg.feature.recommendation.domain

import com.github.korurg.shared.speed.SpeedResult

/** Measures a download speed, implemented outside the recommendation feature. */
interface SpeedMeasurePort {
    /** Runs one measurement against [url]. */
    suspend fun measure(url: String): SpeedResult
}
