package com.github.korurg.feature.title.domain

/** Best known dubbing studio of a release and its user rating. */
data class TitleVoiceAssessment(
    /** Grade. */
    val grade: TitleReleaseGrade,
    /** Studio ID. */
    val studioId: Long?,
    /** Studio name. */
    val studioName: String?,
    /** Rating. */
    val rating: Int?,
)
