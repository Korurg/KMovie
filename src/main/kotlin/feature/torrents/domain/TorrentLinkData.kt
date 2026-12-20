package com.github.korurg.feature.torrents.domain

/** Release metadata joined by hash: what TorrServer itself does not know. */
data class TorrentLinkData(
    /** Tracker. */
    val tracker: String? = null,
    /** Quality label. */
    val quality: String? = null,
)
