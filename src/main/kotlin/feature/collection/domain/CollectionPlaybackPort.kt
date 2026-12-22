package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.playback.PlaybackRequest
import kotlinx.coroutines.flow.StateFlow

/** Starts collection playback through the playback feature and reports TorrServer availability. */
interface CollectionPlaybackPort {
    /** Whether TorrServer is running and playback can start now. */
    val available: StateFlow<Boolean>

    /** Opens [request] in the player. */
    fun play(request: PlaybackRequest)
}
