package com.github.korurg.feature.playback.domain

/** Domain events published by the player, mapped to UI messages by the shell. */
sealed interface PlaybackEvent {
    /** VLC executable is not configured. */
    data object PlayerUnavailable : PlaybackEvent

    /** Starting the VLC process failed. */
    data object PlayerStartFailed : PlaybackEvent

    /** Waking the torrent in TorrServer failed. */
    data object TorrentWakeFailed : PlaybackEvent

    /** The requested file is not present in the torrent. */
    data object FileMissing : PlaybackEvent
}
