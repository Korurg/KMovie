package com.github.korurg.vlc.domain

import com.github.korurg.torrserver.api.response.TorrentFile

/** One playback session: which torrent file is playing and where. */
data class PlaybackRequest(
    val torrentHash: String,
    val filePath: String,
    val fileIndex: Int = 0,
    /** Fallback when the file list is not available: the first video file. */
    val fallbackFile: TorrentFile? = null,
)
