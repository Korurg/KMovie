package com.github.korurg.vlc

import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.domain.Playhead
import com.github.korurg.vlc.domain.VlcAudioStream
import com.github.korurg.vlc.domain.VlcStatus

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
fun resumePosition(progress: WatchProgress?): Int = when {
    progress == null -> 0
    else -> progress.positionSeconds.coerceAtLeast(0)
}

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

/**
 * Picks the file to play from what the server reports now.
 * The path is the identity; the id from the list is only accepted when its path
 * matches, so a reordered file list cannot start the wrong episode.
 */
fun pickFile(files: List<TorrentFile>, request: PlaybackRequest): TorrentFile? {
    if (files.isNotEmpty()) {
        files.firstOrNull { it.path == request.filePath }?.let { return it }
    }
    return request.fallbackFile?.takeIf { it.id > 0 && it.path == request.filePath }
}

/**
 * Folds one VLC status into the known audio selection.
 *
 * The HTTP interface never says which stream is playing (verified against VLC
 * 3.0): it lists the streams and marks the ones whose decoder was created at
 * least once through `Decoded channels`. The first status of a session carries
 * exactly one decoded audio stream — the one VLC started with — so that stream
 * is the selection whatever the launch asked for. A stream that decodes later
 * than the others is the one the viewer switched to; the mark is sticky, so
 * only the first switch away from the initial stream can be told apart this
 * way, and every later one leaves the selection where it is.
 *
 * [initialAudioTrackIndex] is the 0-based audio position passed at launch, when
 * known: it confirms the first decoded stream instead of guessing it.
 */
fun nextAudioSelection(
    previousStreams: List<VlcAudioStream>,
    previousSelected: VlcAudioStream?,
    status: VlcStatus,
    initialAudioTrackIndex: Int? = null,
): VlcAudioStream? {
    val streams = status.audioStreams
    if (streams.isEmpty()) return previousSelected
    if (previousSelected == null) {
        val expected = initialAudioTrackIndex?.let { streams.getOrNull(it) }
        if (expected != null && expected.decoded) return expected
        val decoded = streams.filter { it.decoded }
        return decoded.singleOrNull()
    }
    val knownDecoded = previousStreams.filter { it.decoded }.map { it.streamIndex }.toSet()
    val newlyDecoded = streams.filter { it.decoded && it.streamIndex !in knownDecoded }
    val switch = newlyDecoded.singleOrNull()
    return if (switch != null && switch.streamIndex != previousSelected.streamIndex) switch else previousSelected
}
