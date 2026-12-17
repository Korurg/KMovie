package com.github.korurg.feature.title.domain

/**
 * A torrent the library holds for a title.
 *
 * It is a projection of the release-torrent join, not an entity: the card shows the
 * tracker and the quality from the release and the name and size from the torrent,
 * which is exactly the pair [com.github.korurg.database.ReleaseTorrentRepository]
 * already returns.
 */
data class TitleTorrent(
    /** Hash. */
    val hash: String,
    /** Title. */
    val title: String,
    /** Tracker. */
    val tracker: String?,
    /** Quality. */
    val quality: String?,
    /** Size bytes. */
    val sizeBytes: Long?,
    /** Timestamp TorrServer reports for the torrent; newest first sorts on it. */
    val addedAt: Long?,
)
