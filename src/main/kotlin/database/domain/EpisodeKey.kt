package com.github.korurg.database.domain

/**
 * Season and episode of one stored row, as the repository identifies it.
 *
 * The database owns this shape; the UI's `EpisodeRef` is the card's own and is
 * converted at the boundary. Without the split, `database` had to import a feature
 * package, closing a `feature → database → feature` cycle.
 */
data class EpisodeKey(
    val season: Int,
    val episode: Int?,
    val episodeEnd: Int? = null,
)
