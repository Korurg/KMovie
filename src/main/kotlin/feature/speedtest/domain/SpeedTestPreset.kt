package com.github.korurg.feature.speedtest.domain

/** One ready-to-use speed test target shown in settings. */
data class SpeedTestPreset(
    /** Identifier. */
    val id: String,
    /** Title key. */
    val titleKey: String,
    /** URL. */
    val url: String,
)
