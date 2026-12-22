package com.github.korurg.shared.ranking

/** Seeder count of a release, turned into the same traffic-light scale. */
data class SeedersAssessment(
    /** Grade. */
    val grade: ReleaseGrade,
    /** Seeders. */
    val seeders: Long?,
)
