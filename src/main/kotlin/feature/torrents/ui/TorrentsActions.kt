package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrents.domain.TorrentFilter
import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.shared.torrent.TorrentFile

/** Callbacks of the torrents screen. */
data class TorrentsActions(
    /** Refresh list and storage. */
    val onRefresh: () -> Unit,
    /** Open the magnet dialog. */
    val onAddMagnet: () -> Unit,
    /** Search query changed. */
    val onQueryChanged: (String) -> Unit,
    /** Filter chip selected. */
    val onFilterSelected: (TorrentFilter) -> Unit,
    /** Play a file. */
    val onPlay: (TorrentItem, TorrentFile) -> Unit,
    /** Expand or collapse a card. */
    val onToggle: (String) -> Unit,
    /** Ask for removal confirmation. */
    val onRemove: (TorrentItem) -> Unit,
    /** Unload from memory. */
    val onDrop: (String) -> Unit,
    /** Confirm removal. */
    val onRemoveConfirmed: () -> Unit,
    /** Dismiss removal dialog. */
    val onRemoveDismissed: () -> Unit,
    /** Close magnet dialog. */
    val onMagnetDismissed: () -> Unit,
    /** Magnet link changed. */
    val onMagnetLinkChanged: (String) -> Unit,
    /** Magnet title changed. */
    val onMagnetTitleChanged: (String) -> Unit,
    /** Add the magnet. */
    val onMagnetSubmitted: () -> Unit,
    /** Dismiss notice. */
    val onNoticeDismissed: () -> Unit,
)
