package com.github.korurg.feature.torrents.domain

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

    /** Whether [torrent] belongs to this filter. */
    fun matches(torrent: TorrentItem): Boolean = when (this) {
        ALL -> true

        SEEDING ->
            torrent.state == TorrentItemState.WORKING &&
                (torrent.progress ?: 0f) >= TORRENT_ITEM_PROGRESS_COMPLETE

        DOWNLOADING ->
            torrent.state == TorrentItemState.WORKING &&
                (torrent.progress ?: 0f) < TORRENT_ITEM_PROGRESS_COMPLETE

        METADATA -> torrent.state == TorrentItemState.ADDED || torrent.state == TorrentItemState.GETTING_INFO

        ERROR -> torrent.state == TorrentItemState.CLOSED || torrent.state == TorrentItemState.UNKNOWN
    }
}
