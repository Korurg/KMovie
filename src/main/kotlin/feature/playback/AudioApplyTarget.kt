package com.github.korurg.feature.playback

import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.shared.torrent.TorrentFile

/** Everything needed to apply a preferred studio once VLC reports its audio streams. */
data class AudioApplyTarget(
    /** Whether running. */
    val running: PlaybackSession,
    /** Launch. */
    val launch: VlcLaunch,
    /** Request. */
    val request: PlaybackRequest,
    /** File. */
    val file: TorrentFile,
    /** Title ID. */
    val titleId: Long?,
    /** Studio ID. */
    val studioId: Long,
)
