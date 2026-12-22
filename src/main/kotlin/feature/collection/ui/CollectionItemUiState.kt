package com.github.korurg.feature.collection.ui

import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/** One collection item as the screen renders it. */
internal data class CollectionItemUiState(
    val titleId: Long,
    val name: String,
    val mediaType: MediaType,
    val tmdbId: Long?,
    val releaseYear: Int?,
    val posterPath: String?,
    val status: TitleStatus?,
    val favorite: Boolean,
    val watchedEpisodes: Int,
    val totalEpisodes: Int,
    val lastSeasonNumber: Int?,
    val lastEpisodeNumber: Int?,
    val positionSeconds: Int,
    val durationSeconds: Int,
    val watchCount: Int,
    val lastActivityAt: Long,
    val hasHistory: Boolean,
    val resumeFinished: Boolean,
)
