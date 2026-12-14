package com.github.korurg.database.domain

/** One language's name and air date of an episode. */
data class EpisodeTextRecord(
    val name: String?,
    val overview: String?,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillPath: String?,
)
