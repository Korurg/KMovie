package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TORRENT_PROGRESS_COMPLETE
import com.github.korurg.feature.torrserver.domain.TorrentState

/** Filter chips of the torrents screen. */
enum class TorrentFilter(
    /** Label key filter. */
    val labelKey: String,
) {
    /** ALL filter. */
    ALL("all"),

    /** Seeding filter. */
    SEEDING("torrentFilterSeeding"),

    /** Downloading filter. */
    DOWNLOADING("torrentFilterDownloading"),

    /** Metadata filter. */
    METADATA("torrentFilterMetadata"),

    /** Error filter. */
    ERROR("torrentFilterError"),
    ;

    fun matches(torrent: TorrentStatus): Boolean = when (this) {
        ALL -> true
        SEEDING -> torrent.state == TorrentState.WORKING && (torrent.progress ?: 0f) >= TORRENT_PROGRESS_COMPLETE
        DOWNLOADING -> torrent.state == TorrentState.WORKING && (torrent.progress ?: 0f) < TORRENT_PROGRESS_COMPLETE
        METADATA -> torrent.state == TorrentState.ADDED || torrent.state == TorrentState.GETTING_INFO
        ERROR -> torrent.state == TorrentState.CLOSED || torrent.state == TorrentState.UNKNOWN
    }
}
