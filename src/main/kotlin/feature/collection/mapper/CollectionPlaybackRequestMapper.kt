package com.github.korurg.feature.collection.mapper

import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

/** Builds the player request for the latest watched file of a title. */
internal fun collectionPlaybackRequest(
    titleId: Long,
    latest: WatchProgressRecord,
    restartFromBeginning: Boolean,
): PlaybackRequest = PlaybackRequest(
    torrentHash = latest.torrentHash,
    filePath = latest.filePath,
    fileIndex = latest.fileIndex,
    fallbackFile = TorrentFile(latest.fileIndex, latest.filePath),
    titleId = titleId,
    restartFromBeginning = restartFromBeginning,
)
