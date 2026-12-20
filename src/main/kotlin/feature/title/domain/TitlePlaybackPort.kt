package com.github.korurg.feature.title.domain

import com.github.korurg.shared.playback.PlaybackRequest
import kotlinx.coroutines.flow.StateFlow

/** Playback start and active session, a port to the playback feature. */
interface TitlePlaybackPort {
    /** Starts playback. */
    fun play(request: PlaybackRequest)

    /** The session currently playing, `null` when none. */
    val active: StateFlow<PlaybackRequest?>
}
