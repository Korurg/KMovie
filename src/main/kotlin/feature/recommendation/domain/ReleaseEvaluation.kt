package com.github.korurg.feature.recommendation.domain

/** Everything the release card shows and the ranker compares. */
data class ReleaseEvaluation(
    val key: String,
    val score: Double,
    val speed: SpeedAssessment,
    val voice: VoiceAssessment,
    val seeders: SeedersAssessment,
    val seasonMatches: Boolean?,
)
