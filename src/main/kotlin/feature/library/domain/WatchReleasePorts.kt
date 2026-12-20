package com.github.korurg.feature.library.domain

/** Ports the watch pipeline needs from episodes, audio and playback. */
data class WatchReleasePorts(
    /** Episode file picker. */
    val episodes: LibraryEpisodeFilePort,
    /** Dubbing lookup and storage. */
    val audio: LibraryAudioPort,
    /** Player launcher. */
    val player: LibraryPlaybackPort,
)
