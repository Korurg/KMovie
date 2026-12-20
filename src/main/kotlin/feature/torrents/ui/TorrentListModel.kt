package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentLinkData

/** Data rendered by the torrent list. */
data class TorrentListModel(
    /** Torrents. */
    val torrents: List<TorrentItem>,
    /** Whether expanded. */
    val expanded: Set<String>,
    /** Linked. */
    val linked: Map<String, TorrentLinkData>,
    /** Progress by hash. */
    val progressByHash: Map<String, Map<String, Int>>,
)
