package com.github.korurg.feature.library.mapper

import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

/** Builds the player request for an added library file. */
fun playbackRequest(
    added: LibraryResult.Added,
    titleId: Long?,
    seasonNumber: Int?,
    restartFromBeginning: Boolean,
): PlaybackRequest = PlaybackRequest(
    torrentHash = added.torrentHash,
    filePath = added.filePath,
    fileIndex = added.fileId,
    fallbackFile = TorrentFile(added.fileId, added.filePath),
    titleId = titleId,
    seasonNumber = seasonNumber,
    restartFromBeginning = restartFromBeginning,
)

/** Adds the chosen dubbing and its remembering flag to a playback request. */
fun PlaybackRequest.withAudio(
    audioStudioId: Long?,
    audioTrackIndex: Int?,
    rememberForSeason: Boolean,
): PlaybackRequest = copy(
    audioStudioId = audioStudioId,
    audioTrackIndex = audioTrackIndex,
    rememberForSeason = rememberForSeason,
)
