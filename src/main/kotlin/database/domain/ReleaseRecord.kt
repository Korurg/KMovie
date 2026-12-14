package com.github.korurg.database.domain

import com.github.korurg.shared.video.VideoQuality

/** A stored release, as the card and the library see it. */
data class ReleaseRecord(
    val id: Long,
    val releaseKey: String,
    val title: String,
    val tracker: String?,
    val category: String?,
    val sizeBytes: Long?,
    val quality: VideoQuality?,
    val seeders: Int?,
    val peers: Int?,
    val publishedAt: String?,
    val releaseLink: String?,
    val createdAt: Long,
)
