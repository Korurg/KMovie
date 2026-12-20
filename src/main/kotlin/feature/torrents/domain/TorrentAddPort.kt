package com.github.korurg.feature.torrents.domain

/** Adds a manually entered torrent through the library feature. */
interface TorrentAddPort {
    /** Adds [link] with an optional [title]. */
    suspend fun addManual(link: String, title: String?): TorrentAddOutcome
}
