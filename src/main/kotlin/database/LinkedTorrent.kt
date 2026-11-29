package com.github.korurg.database

import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.TorrServerTorrent

/** A torrent row joined with the release it came from, for the torrents screen. */
data class LinkedTorrent(
    val torrent: TorrServerTorrent,
    val release: JackettRelease,
)
