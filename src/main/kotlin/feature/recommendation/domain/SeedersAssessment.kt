package com.github.korurg.feature.recommendation.domain

/** Seeder count of a release, turned into the same traffic-light scale. */
data class SeedersAssessment(
    val grade: ReleaseGrade,
    val seeders: Long?,
)
