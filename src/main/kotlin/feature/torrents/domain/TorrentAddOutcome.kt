package com.github.korurg.feature.torrents.domain

import com.github.korurg.shared.torrent.TorrentFile

/** Result of adding a magnet from the torrents screen. */
sealed interface TorrentAddOutcome {
    /** Torrent is added and a video file is chosen to play. */
    data class Ready(
        /** Torrent hash. */
        val torrentHash: String,
        /** Chosen video file. */
        val file: TorrentFile,
    ) : TorrentAddOutcome

    /** Torrent is added, but no video file was found. */
    data object NoVideo : TorrentAddOutcome

    /** Adding failed. */
    data class Failed(
        /** Failure reason. */
        val reason: TorrentAddFailure,
    ) : TorrentAddOutcome
}
