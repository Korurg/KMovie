package com.github.korurg.feature.title.ui.mapper

import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.shared.i18n.MessageKey

/** Maps a typed title watch failure to the notice shown by the card. */
internal fun TitleWatchFailure.toMessageKey(): MessageKey = when (this) {
    TitleWatchFailure.NO_LINK -> MessageKey.TORRENT_NO_LINK
    TitleWatchFailure.IN_PROGRESS -> MessageKey.TORRENT_ADD_IN_PROGRESS
    TitleWatchFailure.SERVER_UNAVAILABLE -> MessageKey.TORRSERVER_UNAVAILABLE
    TitleWatchFailure.REQUEST_REJECTED -> MessageKey.TORRENT_ADD_FAILED
    TitleWatchFailure.UNEXPECTED -> MessageKey.TORRENT_ADD_FAILED
    TitleWatchFailure.NO_VIDEO -> MessageKey.TORRENT_ADDED_NO_VIDEO
    TitleWatchFailure.EPISODE_NOT_FOUND -> MessageKey.EPISODE_NOT_IN_RELEASE
}
