package com.github.korurg.shared.speed

/** Tuning of one [DownloadSpeedMeter] measurement. */
data class DownloadSpeedMeterConfig(
    /** Warmup millis. */
    val warmupMillis: Long = DownloadSpeedMeter.WARMUP_MILLIS,
    /** Warmup bytes. */
    val warmupBytes: Long = DownloadSpeedMeter.WARMUP_BYTES,
    /** Measure window millis. */
    val measureWindowMillis: Long = DownloadSpeedMeter.MEASURE_WINDOW_MILLIS,
    /** Max measured bytes. */
    val maxMeasuredBytes: Long = DownloadSpeedMeter.MAX_MEASURED_BYTES,
    /** Min target bytes. */
    val minTargetBytes: Long = DownloadSpeedMeter.MIN_TARGET_BYTES,
    /** Buffer bytes. */
    val bufferBytes: Int = DownloadSpeedMeter.BUFFER_BYTES,
)
