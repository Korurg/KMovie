package com.github.korurg.database.domain.application

/** The studio the user prefers for one title. */
data class TitleAudioPreferenceRecord(
    /** Identifier. */
    val id: Long,
    /** Title identifier. */
    val titleId: Long,
    /** Studio identifier. */
    val studioId: Long,
    /** Updated at. */
    val updatedAt: Long,
)
