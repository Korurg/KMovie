package com.github.korurg.feature.torrents.ui

import com.github.korurg.database.domain.TorrentWithRelease
import com.github.korurg.feature.torrserver.api.response.TorrentStatus

/** Data rendered by the torrent list. */
data class TorrentListModel(
    /** Torrents. */
    val torrents: List<TorrentStatus>,
    /** Whether expanded. */
    val expanded: Set<String>,
    /** Linked. */
    val linked: Map<String, TorrentWithRelease>,
    /** Progress by hash. */
    val progressByHash: Map<String, Map<String, Int>>,
)
