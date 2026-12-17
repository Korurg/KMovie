package com.github.korurg.feature.recommendation.domain

/** Seeder count of a release, turned into the same traffic-light scale. */
data class SeedersAssessment(
    /** Grade. */
    val grade: ReleaseGrade,
    /** Seeders. */
    val seeders: Long?,
)
