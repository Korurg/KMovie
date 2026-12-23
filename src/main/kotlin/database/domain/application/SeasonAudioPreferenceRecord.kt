package com.github.korurg.database.domain.application

/** The studio the user prefers for one season of a series. */
data class SeasonAudioPreferenceRecord(
    /** Identifier. */
    val id: Long,
    /** Title identifier. */
    val titleId: Long,
    /** Season number. */
    val seasonNumber: Int,
    /** Studio identifier. */
    val studioId: Long,
    /** Updated at. */
    val updatedAt: Long,
)
