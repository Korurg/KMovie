package com.github.korurg.feature.playback.domain

/**
 * The playhead of a session: how far it is, how long the file is, and whether it was
 * watched to the end. Immutable, so a tracking loop can publish a new value per read.
 */
data class Playhead(
    val position: Int,
    val duration: Int,
    val finished: Boolean,
)
