package com.github.korurg.feature.playback.domain

/**
 * Timing of a playback session.
 *
 * The playhead is polled far more often than it is written: a read is cheap and keeps
 * the last known position fresh, while a write per read would hammer SQLite for no
 * gain. A closed application loses at most one persist interval.
 */
internal object PlaybackTiming {
    /** How often VLC's HTTP interface is asked for the playhead. */
    const val POLL_INTERVAL_MS = 2_000L

    /** How often the observed playhead is handed to the caller for storing. */
    const val PERSIST_INTERVAL_MS = 10_000L

    /** Consecutive failed status reads after which tracking is considered over. */
    const val MAX_FAILURES = 5

    /** Grace period between asking the player to exit and killing it. */
    const val STOP_GRACE_SECONDS = 3L
}
