package com.github.korurg.shared.ranking

/** Everything the release card shows and the ranker compares. */
data class ReleaseEvaluation(
    /** Stable key. */
    val key: String,
    /** Score. */
    val score: Double,
    /** Speed. */
    val speed: SpeedAssessment,
    /** Voice. */
    val voice: VoiceAssessment,
    /** Seeders. */
    val seeders: SeedersAssessment,
    /** Whether season matches. */
    val seasonMatches: Boolean?,
)
