package com.github.korurg.feature.torrents.ui

import com.github.korurg.shared.torrent.TorrentFile

/** Actions offered by one torrent card. */
data class TorrentCardActions(
    /** Callback invoked on toggle. */
    val onToggle: () -> Unit,
    /** Callback invoked on remove. */
    val onRemove: () -> Unit,
    /** Callback invoked on drop. */
    val onDrop: () -> Unit,
    /** Callback invoked on play. */
    val onPlay: (TorrentFile) -> Unit = {},
)
