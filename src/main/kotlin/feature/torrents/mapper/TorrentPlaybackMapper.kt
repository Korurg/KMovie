package com.github.korurg.feature.torrents.mapper

import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

/** Builds the player request for a torrent file chosen on the torrents screen. */
fun torrentPlaybackRequest(torrentHash: String, file: TorrentFile): PlaybackRequest = PlaybackRequest(
    torrentHash = torrentHash,
    filePath = file.path,
    fileIndex = file.id,
    fallbackFile = file,
)
