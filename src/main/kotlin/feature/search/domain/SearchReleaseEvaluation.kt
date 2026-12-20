package com.github.korurg.feature.search.domain

/** Everything the release card shows and the ranker compares. */
data class SearchReleaseEvaluation(
    /** Stable key. */
    val key: String,
    /** Score. */
    val score: Double,
    /** Speed. */
    val speed: SearchSpeedAssessment,
    /** Voice. */
    val voice: SearchVoiceAssessment,
    /** Seeders. */
    val seeders: SearchSeedersAssessment,
    /** Whether the target season matches. */
    val seasonMatches: Boolean?,
)
