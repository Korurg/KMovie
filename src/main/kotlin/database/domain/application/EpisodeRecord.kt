package com.github.korurg.database.domain.application

/** A stored episode, identified by its row id and its place in the season. */
data class EpisodeRecord(
    /** Identifier. */
    val id: Long,
    /** Season number. */
    val seasonNumber: Int,
    /** Episode number. */
    val episodeNumber: Int?,
    /** Episode end number. */
    val episodeEndNumber: Int?,
)
