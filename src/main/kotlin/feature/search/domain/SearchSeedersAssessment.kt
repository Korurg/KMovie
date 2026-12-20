package com.github.korurg.feature.search.domain

/** Seeder count of a release, on the traffic-light scale. */
data class SearchSeedersAssessment(
    /** Grade. */
    val grade: SearchReleaseGrade,
    /** Seeders. */
    val seeders: Long?,
)
