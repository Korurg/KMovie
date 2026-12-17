package com.github.korurg.feature.torrserver.domain

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.shared.torrent.TorrentFile

/** Result of adding a search result to TorrServer. Playback itself is not part of this step. */
sealed interface AddTorrentResult {
    /** Torrent is in the library, the video file is chosen and the stream URL is ready. */
    data class Ready(
        /** Status. */
        val status: TorrentStatus,
        /** Video. */
        val video: TorrentFile,
        /** Play URL. */
        val playUrl: String,
    ) : AddTorrentResult

    /** Torrent was added, but metadata never arrived or it holds no video file. */
    data class NoVideo(
        /** Status. */
        val status: TorrentStatus?,
    ) : AddTorrentResult

    data class Failed(
        /** Message key. */
        val messageKey: String,
    ) : AddTorrentResult
}
