package com.github.korurg.database.domain.application

/** One spelling of a dubbing studio's name. */
data class StudioAliasRecord(
    /** Studio identifier. */
    val studioId: Long,
    /** The alias exactly as it was seen. */
    val alias: String,
    /** The match key: normalized form of the alias. */
    val normalizedKey: String,
)
