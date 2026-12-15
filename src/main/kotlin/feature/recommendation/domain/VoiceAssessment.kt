package com.github.korurg.feature.recommendation.domain

/** Best known dubbing studio of a release and its user rating. */
data class VoiceAssessment(
    val grade: ReleaseGrade,
    val studioId: Long?,
    val studioName: String?,
    val rating: Int?,
)
