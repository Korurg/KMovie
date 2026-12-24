package com.github.korurg.feature.search.ui.mapper

import com.github.korurg.feature.search.domain.SearchWatchFailure
import com.github.korurg.shared.i18n.MessageKey

/** Maps a typed watch failure to the notice shown by search. */
internal fun SearchWatchFailure.toMessageKey(): MessageKey = when (this) {
    SearchWatchFailure.NO_LINK -> MessageKey.TORRENT_NO_LINK
    SearchWatchFailure.IN_PROGRESS -> MessageKey.TORRENT_ADD_IN_PROGRESS
    SearchWatchFailure.SERVER_UNAVAILABLE -> MessageKey.TORRSERVER_UNAVAILABLE
    SearchWatchFailure.REQUEST_REJECTED -> MessageKey.TORRENT_ADD_FAILED
    SearchWatchFailure.UNEXPECTED -> MessageKey.TORRENT_ADD_FAILED
    SearchWatchFailure.NO_VIDEO -> MessageKey.TORRENT_ADDED_NO_VIDEO
    SearchWatchFailure.EPISODE_NOT_FOUND -> MessageKey.EPISODE_NOT_IN_RELEASE
}
