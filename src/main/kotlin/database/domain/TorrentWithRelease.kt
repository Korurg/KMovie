package com.github.korurg.database.domain

import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.TorrServerTorrent

/**
 * A torrent with the release it came from.
 *
 * One row of the release-torrent link, flattened for screens: the torrents view shows
 * the tracker and quality TorrServer itself does not know. Both fields are entities,
 * so neither the link nor the join is repeated per screen.
 */
data class TorrentWithRelease(val torrent: TorrServerTorrent, val release: JackettRelease)
