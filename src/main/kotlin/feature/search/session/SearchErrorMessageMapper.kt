package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.shared.i18n.MessageKey

/** Maps a typed search failure to the message shown by search. */
internal fun searchErrorMessage(error: SearchFailure): MessageKey = when (error) {
    SearchFailure.NOT_CONFIGURED -> MessageKey.SEARCH_CONFIGURE_JACKETT
    SearchFailure.UNAVAILABLE -> MessageKey.SEARCH_JACKETT_UNAVAILABLE
    SearchFailure.UNREACHABLE -> MessageKey.TMDB_UNREACHABLE
    SearchFailure.FAILED -> MessageKey.SEARCH_FAILED
}
