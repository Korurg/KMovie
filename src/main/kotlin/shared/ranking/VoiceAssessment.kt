package com.github.korurg.shared.ranking

/** Best known dubbing studio of a release and its user rating. */
data class VoiceAssessment(
    /** Grade. */
    val grade: ReleaseGrade,
    /** Studio ID. */
    val studioId: Long?,
    /** Studio name. */
    val studioName: String?,
    /** Rating. */
    val rating: Int?,
)
