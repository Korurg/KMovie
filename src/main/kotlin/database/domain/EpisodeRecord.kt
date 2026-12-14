package com.github.korurg.database.domain

/** A stored episode, identified by its row id and its place in the season. */
data class EpisodeRecord(
    val id: Long,
    val seasonNumber: Int,
    val episodeNumber: Int?,
    val episodeEndNumber: Int?,
)
