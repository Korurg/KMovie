package com.github.korurg.feature.playback

import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcStatus

/**
 * Share of a file that counts as watched to the end.
 *
 * The end can only be guessed: the credits roll, VLC stops a second early, the user
 * closes the window during the last scene. A share of the length is the same guess
 * for a two-hour film and a twenty-minute episode, which a fixed number of seconds is
 * not — fifteen seconds is nothing at the end of a film and most of an episode's
 * opening.
 */
const val WATCHED_TO_END_FRACTION: Float = 0.95f

/**
 * Whether [position] reached the guessed end of a file lasting [duration] seconds.
 *
 * An unknown duration (VLC reports 0 before it reads the container) answers `false`:
 * nothing is finished on a guess that has no length behind it.
 */
fun isWatchedToEnd(position: Int, duration: Int): Boolean =
    duration > 0 && position >= duration * WATCHED_TO_END_FRACTION

/**
 * Where playback should start.
 *
 * The stored playhead is always honoured, including for a file already counted as
 * watched: that verdict comes from a share of the length and is only a guess, so the
 * user is never denied the last minutes they may not have seen. A file with no history
 * starts from zero; a stored position is resumed as it is.
 */
fun resumePosition(progress: WatchProgressRecord?): Int = when {
    progress == null -> 0
    else -> progress.positionSeconds.coerceAtLeast(0)
}

/**
 * Where playback actually starts for a request.
 *
 * Clicking a watched episode is an explicit replay and starts from zero; ordinary
 * playback resumes the stored playhead.
 */
fun startPosition(progress: WatchProgressRecord?, restartFromBeginning: Boolean): Int =
    if (restartFromBeginning) 0 else resumePosition(progress)

/**
 * Folds one VLC status into the session's playhead.
 *
 * Two behaviours of the interface matter here (verified against VLC 3.0):
 * - on stop, `time` resets to `0`, so the maximum ever seen is kept;
 * - at the end of a file, `length` also drops to `0`, so "is this finished" cannot be
 *   read from the status alone — it is decided by comparing the playhead with the
 *   longest duration the session has seen.
 *
 * Once a session reached the end the flag stays: it is a record of what happened, not
 * a switch to be flipped back by a later partial re-watch.
 */
fun nextPlayhead(current: Playhead, status: VlcStatus): Playhead {
    val duration = if (status.length > 0) status.length else current.duration
    val seen = status.resumeSeconds
    val position = if (seen > current.position) seen else current.position
    val finished = current.finished || isWatchedToEnd(position, duration)
    return Playhead(position, duration, finished)
}
