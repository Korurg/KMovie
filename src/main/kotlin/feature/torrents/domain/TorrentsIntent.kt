package com.github.korurg.feature.torrents.domain

import com.github.korurg.shared.torrent.TorrentFile

/** User actions of the torrents screen, sent as typed intents to the state holder. */
sealed interface TorrentsIntent {
    /** Expands or collapses one torrent card. */
    data class ToggleExpanded(
        /** Torrent hash. */
        val hash: String,
    ) : TorrentsIntent

    /** Asks for confirmation before removing [torrent]. */
    data class RemoveRequested(val torrent: TorrentItem) : TorrentsIntent

    /** Confirms removing the pending torrent. */
    data object RemoveConfirmed : TorrentsIntent

    /** Dismisses the removal confirmation. */
    data object RemoveDismissed : TorrentsIntent

    /** Unloads the torrent from memory. */
    data class Drop(
        /** Torrent hash. */
        val hash: String,
    ) : TorrentsIntent

    /** Plays [file] of [torrent]. */
    data class PlayFile(val torrent: TorrentItem, val file: TorrentFile) : TorrentsIntent
}
