package com.github.korurg.vlc

import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.domain.Playhead
import com.github.korurg.vlc.domain.VlcStatus

/**
 * Where playback should start.
 *
 * A file watched to the end starts over; everything else resumes. The last few
 * seconds of a film are treated as finished too, because pressing Watch again just to
 * see the closing credits is never what the user wants.
 */
fun resumePosition(progress: WatchProgress?): Int = when {
    progress == null -> 0
    progress.finished -> 0
    progress.durationSeconds > 0 &&
        progress.positionSeconds >= progress.durationSeconds - FINISHED_MARGIN_SECONDS -> 0

    else -> progress.positionSeconds.coerceAtLeast(0)
}

/**
 * How far from the end a file still counts as watched. VLC reaches `stopped` a
 * second or two before the last frame, and the very end is credits.
 */
private const val FINISHED_MARGIN_SECONDS = 15

/**
 * Folds one VLC status into the session's playhead.
 *
 * Two behaviours of the interface matter here (verified against VLC 3.0):
 * - on stop, `time` resets to `0`, so the maximum ever seen is kept;
 * - at the end of a file, `length` also drops to `0`, so "is this finished" cannot be
 *   read from the status alone — it is decided by comparing the playhead with the
 *   longest duration the session has seen.
 */
fun nextPlayhead(current: Playhead, status: VlcStatus): Playhead {
    val duration = if (status.length > 0) status.length else current.duration
    val seen = status.resumeSeconds
    val position = if (seen > current.position) seen else current.position
    val finished = current.finished ||
        (duration > 0 && position >= duration - FINISHED_MARGIN_SECONDS)
    return Playhead(position, duration, finished)
}

/**
 * Picks the file to play from what the server reports now.
 *
 * The path is the identity; the id from the list is only accepted when its path
 * matches, so a reordered file list cannot start the wrong episode.
 */
fun pickFile(files: List<TorrentFile>, request: PlaybackRequest): TorrentFile? {
    if (files.isNotEmpty()) {
        files.firstOrNull { it.path == request.filePath }?.let { return it }
    }
    return request.fallbackFile?.takeIf { it.id > 0 && it.path == request.filePath }
}
