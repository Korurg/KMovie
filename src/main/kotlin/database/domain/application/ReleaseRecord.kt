package com.github.korurg.database.domain.application

import com.github.korurg.shared.video.VideoQuality

/** A stored release, as the card and the library see it. */
data class ReleaseRecord(
    /** Identifier. */
    val id: Long,
    /** Release key. */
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
    /** Created at. */
    val createdAt: Long,
)
