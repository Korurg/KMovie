package com.github.korurg.database.domain.application

/** The row that links a Jackett release to a title. */
data class TitleReleaseLinkRecord(
    /** Identifier. */
    val id: Long,
    /** Title identifier. */
    val titleId: Long,
    /** Release identifier. */
    val releaseId: Long,
    /** Created at. */
    val createdAt: Long,
)
