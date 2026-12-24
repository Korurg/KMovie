package com.github.korurg.feature.library.domain

/** Why adding a release to the library failed. */
enum class LibraryFailure {
    /** The release carries no torrent or magnet link. */
    NO_LINK,

    /** The same release is already being added. */
    IN_PROGRESS,

    /** TorrServer cannot be reached. */
    SERVER_UNAVAILABLE,

    /** TorrServer rejected the add request. */
    REQUEST_REJECTED,

    /** An unexpected failure happened while adding. */
    UNEXPECTED,

    /** The torrent was added but no video file could be chosen. */
    NO_VIDEO,

    /** The torrent was added but it does not hold the selected episode. */
    EPISODE_NOT_FOUND,
}
