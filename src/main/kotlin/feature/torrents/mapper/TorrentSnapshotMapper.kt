package com.github.korurg.feature.torrents.mapper

import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentItemState
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.feature.torrserver.domain.magnetLink

/** Maps a TorrServer snapshot to the torrents feature's own row model. */
fun TorrentSnapshot.toTorrentItem(): TorrentItem = TorrentItem(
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
    state = state.toTorrentItemState(),
    files = files,
    allFiles = allFiles,
    statString = statString,
    connectedSeeders = connectedSeeders,
    activePeers = activePeers,
    magnetLink = magnetLink(hash, displayTitle),
)

private fun TorrentState.toTorrentItemState(): TorrentItemState = when (this) {
    TorrentState.ADDED -> TorrentItemState.ADDED
    TorrentState.GETTING_INFO -> TorrentItemState.GETTING_INFO
    TorrentState.PRELOAD -> TorrentItemState.PRELOAD
    TorrentState.WORKING -> TorrentItemState.WORKING
    TorrentState.CLOSED -> TorrentItemState.CLOSED
    TorrentState.IN_DB -> TorrentItemState.IN_DB
    TorrentState.UNKNOWN -> TorrentItemState.UNKNOWN
}
