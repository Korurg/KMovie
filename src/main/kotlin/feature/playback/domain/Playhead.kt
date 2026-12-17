package com.github.korurg.feature.playback.domain

/**
 * The playhead of a session: how far it is, how long the file is, and whether it was
 * watched to the end. Immutable, so a tracking loop can publish a new value per read.
 */
data class Playhead(
    /** Position. */
    val position: Int,
    /** Duration. */
    val duration: Int,
    /** Whether finished. */
    val finished: Boolean,
)
