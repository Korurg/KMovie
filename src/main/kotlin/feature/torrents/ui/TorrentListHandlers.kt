package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.shared.torrent.TorrentFile

/** Callbacks of the torrent list rows. */
data class TorrentListHandlers(
    /** Callback invoked on play. */
    val onPlay: (TorrentStatus, TorrentFile) -> Unit,
    /** Callback invoked on toggle. */
    val onToggle: (String) -> Unit,
    /** Callback invoked on remove. */
    val onRemove: (TorrentStatus) -> Unit,
    /** Callback invoked on drop. */
    val onDrop: (String) -> Unit,
)
