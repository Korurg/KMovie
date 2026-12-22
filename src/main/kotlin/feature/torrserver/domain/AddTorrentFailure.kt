package com.github.korurg.feature.torrserver.domain

/** Why adding a torrent to TorrServer failed. */
enum class AddTorrentFailure {
    /** The release carries no magnet or torrent link. */
    NO_LINK,

    /** The same link is already being added. */
    IN_PROGRESS,

    /** TorrServer cannot be reached. */
    SERVER_UNAVAILABLE,

    /** TorrServer rejected the add request. */
    REQUEST_REJECTED,

    /** An unexpected failure happened while adding. */
    UNEXPECTED,
}
