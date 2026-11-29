package com.github.korurg.ui.torrents

import com.github.korurg.torrserver.domain.TorrentState
import com.github.korurg.torrserver.api.response.TorrentStatus

/** Filter chips of the torrents screen. */
enum class TorrentFilter(val labelKey: String) {
    ALL("all"),
    SEEDING("torrentFilterSeeding"),
    DOWNLOADING("torrentFilterDownloading"),
    METADATA("torrentFilterMetadata"),
    ERROR("torrentFilterError");

    fun matches(torrent: TorrentStatus): Boolean = when (this) {
        ALL -> true
        SEEDING -> torrent.state == TorrentState.WORKING && (torrent.progress ?: 0f) >= COMPLETE
        DOWNLOADING -> torrent.state == TorrentState.WORKING && (torrent.progress ?: 0f) < COMPLETE
        METADATA -> torrent.state == TorrentState.ADDED || torrent.state == TorrentState.GETTING_INFO
        ERROR -> torrent.state == TorrentState.CLOSED || torrent.state == TorrentState.UNKNOWN
    }

    private companion object {
        /** Progress at which a working torrent counts as fully downloaded. */
        const val COMPLETE = 0.999f
    }
}
