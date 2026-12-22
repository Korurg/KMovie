package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/** One title in a collection section, with its latest playback progress. */
internal data class CollectionItem(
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
    val resumeTorrentHash: String?,
    val resumeFilePath: String?,
    val resumeFileIndex: Int,
    val resumeFinished: Boolean,
)
