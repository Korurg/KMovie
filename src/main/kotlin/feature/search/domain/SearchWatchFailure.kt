package com.github.korurg.feature.search.domain

/** Why watching a release from search failed. */
enum class SearchWatchFailure {
    /** No torrent or magnet link. */
    NO_LINK,

    /** The add request is already running. */
    IN_PROGRESS,

    /** TorrServer cannot be reached. */
    SERVER_UNAVAILABLE,

    /** TorrServer rejected the add request. */
    REQUEST_REJECTED,

    /** Unexpected watch failure. */
    UNEXPECTED,

    /** The torrent has no video file. */
    NO_VIDEO,

    /** The torrent does not hold the selected episode. */
    EPISODE_NOT_FOUND,
}
