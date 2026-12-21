package com.github.korurg.database.domain.application

/** One language's name and air date of an episode. */
data class EpisodeTextRecord(
    /** Name. */
    val name: String?,
    /** Overview text. */
    val overview: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** Still path. */
    val stillPath: String?,
)
