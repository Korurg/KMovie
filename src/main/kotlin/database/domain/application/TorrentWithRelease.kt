package com.github.korurg.database.domain.application

/**
 * A torrent with the release it came from.
 *
 * One row of the release-torrent link, flattened for screens: the torrents view shows
 * the tracker and quality TorrServer itself does not know. Both sides are records, so
 * neither the link nor the join is repeated per screen and no entity leaks out.
 */
data class TorrentWithRelease(
    /** Torrent. */
    val torrent: TorrentRecord,
    /** Release. */
    val release: ReleaseRecord,
)
