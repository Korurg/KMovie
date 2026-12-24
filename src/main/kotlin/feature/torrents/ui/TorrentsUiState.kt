package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrents.domain.TorrentFilter
import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentLinkData
import com.github.korurg.feature.torrents.domain.TorrentStorage
import com.github.korurg.feature.torrents.domain.TorrentsServerState
import com.github.korurg.feature.torrents.domain.TorrentsStats
import com.github.korurg.shared.i18n.MessageKey

/** Immutable UI state of the torrents screen. */
data class TorrentsUiState(
    /** All torrents reported by the server. */
    val torrents: List<TorrentItem> = emptyList(),
    /** Torrents matching the current filter and query. */
    val visibleTorrents: List<TorrentItem> = emptyList(),
    /** Selected filter. */
    val filter: TorrentFilter = TorrentFilter.ALL,
    /** Search query. */
    val query: String = "",
    /** Matching torrent count per filter. */
    val filterCounts: Map<TorrentFilter, Int> = emptyMap(),
    /** Disk usage. */
    val storage: TorrentStorage = TorrentStorage(),
    /** Header counters. */
    val stats: TorrentsStats = TorrentsStats(),
    /** Last list error. */
    val error: MessageKey? = null,
    /** Current TorrServer lifecycle. */
    val serverState: TorrentsServerState = TorrentsServerState.Idle,
    /** Release metadata by hash. */
    val linked: Map<String, TorrentLinkData> = emptyMap(),
    /** Expanded card hashes. */
    val expanded: Set<String> = emptySet(),
    /** Torrent awaiting removal confirmation. */
    val pendingRemoval: TorrentItem? = null,
    /** Whether the magnet dialog is open. */
    val magnetOpen: Boolean = false,
    /** Magnet dialog link text. */
    val magnetLink: String = "",
    /** Magnet dialog optional title text. */
    val magnetTitle: String = "",
    /** Whether the magnet link is valid. */
    val magnetLinkValid: Boolean = false,
    /** Pending notice. */
    val notice: MessageKey? = null,
    /** Resume positions by hash and file path. */
    val progressByHash: Map<String, Map<String, Int>> = emptyMap(),
    /** Whether the initial torrent list is still loading or TorrServer is preparing. */
    val loading: Boolean = true,
)
