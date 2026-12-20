package com.github.korurg.feature.title.domain

/** Seeder count of a release, turned into the traffic-light scale. */
data class TitleSeedersAssessment(
    /** Grade. */
    val grade: TitleReleaseGrade,
    /** Seeders. */
    val seeders: Long?,
)
