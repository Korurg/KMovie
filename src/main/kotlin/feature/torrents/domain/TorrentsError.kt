package com.github.korurg.feature.torrents.domain

/** Why the last torrent list refresh failed. */
enum class TorrentsError {
    /** TorrServer does not answer. */
    UNAVAILABLE,

    /** TorrServer rejected or failed the list request. */
    LIST_FAILED,
}
