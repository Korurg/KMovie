package com.github.korurg.feature.playback.client

import com.github.korurg.feature.playback.domain.PreferredAudio
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

/** Everything needed to settle the audio of a started session once VLC reports its streams. */
data class AudioStartupTarget(
    /** Running session. */
    val running: PlaybackSession,
    /** VLC launch. */
    val launch: VlcLaunch,
    /** Request that started the session. */
    val request: PlaybackRequest,
    /** Playing file. */
    val file: TorrentFile,
    /** Title id, when known. */
    val titleId: Long?,
    /** Preferred studio and track from the remembered choices. */
    val preferred: PreferredAudio,
)
