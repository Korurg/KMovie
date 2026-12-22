package com.github.korurg.feature.torrserver.mapper

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot

/** Maps the wire torrent status to the integration's public domain model. */
internal fun TorrentStatus.toSnapshot(): TorrentSnapshot = TorrentSnapshot(
    hash = hash,
    title = title,
    name = name,
    category = category,
    poster = poster,
    timestamp = timestamp,
    torrentSize = torrentSize,
    loadedSize = loadedSize,
    preloadedBytes = preloadedBytes,
    downloadSpeed = downloadSpeed,
    uploadSpeed = uploadSpeed,
    state = state,
    files = files,
    allFiles = allFiles,
    statString = statString,
    connectedSeeders = connectedSeeders,
    activePeers = activePeers,
)
