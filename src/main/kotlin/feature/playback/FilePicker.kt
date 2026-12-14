package com.github.korurg.feature.playback

import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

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
