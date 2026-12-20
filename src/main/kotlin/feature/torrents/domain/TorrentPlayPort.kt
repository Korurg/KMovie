package com.github.korurg.feature.torrents.domain

import com.github.korurg.shared.torrent.TorrentFile

/** Starts playback through the playback feature. */
interface TorrentPlayPort {
    /** Plays [file] of the torrent with [torrentHash]. */
    fun play(torrentHash: String, file: TorrentFile)
}
