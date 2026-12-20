package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.shared.torrent.TorrentFile

/** Callbacks of the torrent list rows. */
data class TorrentListHandlers(
    /** Callback invoked on play. */
    val onPlay: (TorrentItem, TorrentFile) -> Unit,
    /** Callback invoked on toggle. */
    val onToggle: (String) -> Unit,
    /** Callback invoked on remove. */
    val onRemove: (TorrentItem) -> Unit,
    /** Callback invoked on drop. */
    val onDrop: (String) -> Unit,
)
