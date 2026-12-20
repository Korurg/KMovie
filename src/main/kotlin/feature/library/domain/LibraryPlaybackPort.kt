package com.github.korurg.feature.library.domain

import com.github.korurg.shared.playback.PlaybackRequest

/** Starts playback for a release the library just added. */
interface LibraryPlaybackPort {
    /** Opens [request] in the player. */
    fun play(request: PlaybackRequest)
}
