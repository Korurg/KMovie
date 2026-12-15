package com.github.korurg.feature.speedtest.domain

/** One ready-to-use speed test target shown in settings. */
data class SpeedTestPreset(
    val id: String,
    val titleKey: String,
    val url: String,
)
