package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.library.domain.EpisodeFilePlayback
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.title.domain.TitleEpisodePlayback
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome

/** Maps the library watch outcome to the title card outcome. */
fun WatchOutcome.toTitleWatchOutcome(): TitleWatchOutcome = when (this) {
    WatchOutcome.Watching -> TitleWatchOutcome.Watching
    is WatchOutcome.Failed -> TitleWatchOutcome.Failed(reason.toTitleFailure())
}

/** Maps the library failure reason to the title card failure reason. */
fun LibraryFailure.toTitleFailure(): TitleWatchFailure = when (this) {
    LibraryFailure.NO_LINK -> TitleWatchFailure.NO_LINK
    LibraryFailure.IN_PROGRESS -> TitleWatchFailure.IN_PROGRESS
    LibraryFailure.SERVER_UNAVAILABLE -> TitleWatchFailure.SERVER_UNAVAILABLE
    LibraryFailure.REQUEST_REJECTED -> TitleWatchFailure.REQUEST_REJECTED
    LibraryFailure.UNEXPECTED -> TitleWatchFailure.UNEXPECTED
    LibraryFailure.NO_VIDEO -> TitleWatchFailure.NO_VIDEO
    LibraryFailure.EPISODE_NOT_FOUND -> TitleWatchFailure.EPISODE_NOT_FOUND
}

/** Maps the title card's episode playback request to the library request. */
fun TitleEpisodePlayback.toEpisodeFilePlayback(): EpisodeFilePlayback = EpisodeFilePlayback(
    torrentHash = torrentHash,
    filePath = filePath,
    fileId = fileId,
    result = release,
    titleId = titleId,
    seasonNumber = seasonNumber,
    restartFromBeginning = restartFromBeginning,
)
