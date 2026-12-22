package com.github.korurg.feature.torrents.domain

/** Why adding a magnet from the torrents screen failed. */
enum class TorrentAddFailure {
    /** The input carries no valid torrent or magnet link. */
    NO_LINK,

    /** The same link is already being added. */
    IN_PROGRESS,

    /** TorrServer cannot be reached. */
    SERVER_UNAVAILABLE,

    /** TorrServer rejected the request. */
    REQUEST_REJECTED,

    /** Unexpected add failure. */
    UNEXPECTED,
}
