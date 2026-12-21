package com.github.korurg.database.domain.application

import com.github.korurg.shared.media.MediaType

/** Fields of a TMDB-known title to store, deduplicated by media type and TMDB id. */
data class TitleSaveRequest(
    /** Media type. */
    val mediaType: MediaType,
    /** TMDB ID. */
    val tmdbId: Long,
    /** Translation. */
    val translation: TitleTranslation,
    /** TMDB poster path. */
    val posterPath: String?,
    /** TMDB backdrop path. */
    val backdropPath: String?,
    /** Release year. */
    val releaseYear: Int?,
    /** Average vote. */
    val voteAverage: Double?,
)
