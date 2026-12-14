package com.github.korurg.database.domain

import com.github.korurg.shared.media.MediaType

/**
 * A stored title as the rest of the app sees it.
 *
 * The Jimmer entity stays inside `database`: a feature receives this record, so a
 * schema change does not ripple through screens, and the entity's generated drafts
 * never become an accidental API.
 */
data class TitleRecord(
    val id: Long,
    val mediaType: MediaType,
    val releaseYear: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Double?,
    /** True when the title only exists from a Jackett release and TMDB has not matched it. */
    val releaseBorn: Boolean,
)
