package com.github.korurg.database.domain.application

import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/** A title that may be offered by the taste survey. */
data class TasteCandidateRecord(
    /** Title identifier. */
    val titleId: Long,
    /** Localized display name, or the release fallback name. */
    val name: String,
    /** TMDB poster path. */
    val posterPath: String?,
    /** Media type. */
    val mediaType: MediaType,
    /** Collection status, or `null` when the title has no collection mark. */
    val status: TitleStatus?,
    /** TMDB genre identifiers for [mediaType]. */
    val genres: Set<Int>,
)
