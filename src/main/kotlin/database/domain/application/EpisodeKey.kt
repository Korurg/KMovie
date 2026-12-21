package com.github.korurg.database.domain.application

/**
 * Season and episode of one stored row, as the repository identifies it.
 *
 * The database owns this shape; the UI's `EpisodeRef` is the card's own and is
 * converted at the boundary. Without the split, `database` had to import a feature
 * package, closing a `feature → database → feature` cycle.
 */
data class EpisodeKey(
    /** Season. */
    val season: Int,
    /** Episode. */
    val episode: Int?,
    /** Episode end. */
    val episodeEnd: Int? = null,
)
