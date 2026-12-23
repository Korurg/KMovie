package com.github.korurg.shared.playback

import com.github.korurg.shared.torrent.TorrentFile

/**
 * One playback session: which torrent file is playing and where.
 *
 * [titleId] is the card the watch came from, when any: the title-wide dubbing
 * preference is read from and written through it. [audioStudioId] and
 * [audioTrackIndex] are the picker's explicit choice and win over the
 * remembered per-file and per-title ones; the index counts audio streams only,
 * 0-based, the same number VLC accepts as `--audio-track`. [seasonNumber] is the
 * season the started file belongs to, when known, so the season preference is
 * consulted and saved; [rememberForSeason] asks playback to remember the chosen
 * studio for that season.
 * [restartFromBeginning] is set when a watched episode is clicked again: the stored
 * end position must not be resumed in that case.
 */
data class PlaybackRequest(
    /** Torrent hash. */
    val torrentHash: String,
    /** File path. */
    val filePath: String,
    /** File index. */
    val fileIndex: Int = 0,
    /** Fallback when the file list is not available: the first video file. */
    val fallbackFile: TorrentFile? = null,
    val titleId: Long? = null,
    val audioStudioId: Long? = null,
    val audioTrackIndex: Int? = null,
    val seasonNumber: Int? = null,
    val rememberForSeason: Boolean = false,
    val restartFromBeginning: Boolean = false,
)
