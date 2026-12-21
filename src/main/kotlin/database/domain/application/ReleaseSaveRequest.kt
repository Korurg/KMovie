package com.github.korurg.database.domain.application

import com.github.korurg.shared.video.VideoQuality

/** Fields of a release to store, deduplicated by [releaseKey]. */
data class ReleaseSaveRequest(
    val releaseKey: String,
    /** Title. */
    val title: String,
    /** Tracker. */
    val tracker: String?,
    /** Category. */
    val category: String?,
    /** Size bytes. */
    val sizeBytes: Long?,
    /** Quality. */
    val quality: VideoQuality?,
    /** Seeders. */
    val seeders: Int?,
    /** Peers. */
    val peers: Int?,
    /** Published at. */
    val publishedAt: String?,
    /** Release link. */
    val releaseLink: String?,
)
