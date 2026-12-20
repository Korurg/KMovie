package com.github.korurg.feature.search.domain

/** Best known dubbing studio of a release and its rating. */
data class SearchVoiceAssessment(
    /** Grade. */
    val grade: SearchReleaseGrade,
    /** Studio ID. */
    val studioId: Long?,
    /** Studio name. */
    val studioName: String?,
    /** Rating. */
    val rating: Int?,
)
