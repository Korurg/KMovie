package com.github.korurg.feature.taste.domain

import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/**
 * A title the survey may show.
 *
 * [genres] are TMDB genre identifiers for [mediaType]; [rating] is the stored survey
 * rating (`null` until rated).
 */
data class TasteCandidate(
    /** Title identifier. */
    val titleId: Long,
    /** Display name. */
    val name: String,
    /** TMDB poster path. */
    val posterPath: String?,
    /** Media type. */
    val mediaType: MediaType,
    /** Collection status, or `null` when unmarked. */
    val status: TitleStatus?,
    /** Survey rating, or `null` when not rated. */
    val rating: Int?,
    /** TMDB genre identifiers for [mediaType]. */
    val genres: Set<Int> = emptySet(),
)
