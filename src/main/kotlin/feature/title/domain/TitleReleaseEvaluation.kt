package com.github.korurg.feature.title.domain

/** Everything the release card shows and the ranker compares. */
data class TitleReleaseEvaluation(
    /** Stable key. */
    val key: String,
    /** Score. */
    val score: Double,
    /** Speed. */
    val speed: TitleSpeedAssessment,
    /** Voice. */
    val voice: TitleVoiceAssessment,
    /** Seeders. */
    val seeders: TitleSeedersAssessment,
    /** Whether season matches. */
    val seasonMatches: Boolean?,
)
