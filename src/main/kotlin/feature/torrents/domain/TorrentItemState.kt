package com.github.korurg.feature.torrents.domain

/** Torrent lifecycle state owned by the torrents feature. */
enum class TorrentItemState {
    /** Added torrent state. */
    ADDED,

    /** Getting metadata. */
    GETTING_INFO,

    /** Preloading. */
    PRELOAD,

    /** Actively downloading or seeding. */
    WORKING,

    /** Closed with an error. */
    CLOSED,

    /** Only in the library database. */
    IN_DB,

    /** Unknown state reported by the server. */
    UNKNOWN,
    ;

    /** Whether the torrent is loaded in memory right now. */
    val inMemory: Boolean
        get() = this == ADDED || this == GETTING_INFO || this == PRELOAD || this == WORKING
}
