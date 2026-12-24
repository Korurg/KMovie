package com.github.korurg.feature.title.screen

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile

/** Continues the file the card was opened from. */
fun TitleScreenScenarioService.playResume(titleId: Long?, resume: TitleCardModel.ResumeFile?, resumeFileIndex: Int) {
    val file = resume ?: return
    playbackPort.play(
        PlaybackRequest(
            torrentHash = file.torrentHash,
            filePath = file.filePath,
            fileIndex = resumeFileIndex,
            fallbackFile = TorrentFile(resumeFileIndex, file.filePath),
            titleId = titleId,
            seasonNumber = file.season,
        ),
    )
}
