package com.github.korurg.feature.torrents.mapper

import com.github.korurg.database.domain.application.TorrentWithRelease
import com.github.korurg.feature.torrents.domain.TorrentLinkData

/** Flattens the release-torrent join to the two fields the torrent card displays. */
fun TorrentWithRelease.toLinkData(): TorrentLinkData = TorrentLinkData(
    tracker = release.tracker,
    quality = release.quality?.label,
)
