package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.shared.i18n.MessageKey

/** Maps a search failure to its user-facing message. */
internal fun searchErrorMessage(error: SearchFailure): MessageKey = when (error) {
    SearchFailure.NOT_CONFIGURED -> MessageKey.SEARCH_CONFIGURE_JACKETT
    SearchFailure.UNAVAILABLE -> MessageKey.SEARCH_JACKETT_UNAVAILABLE
    else -> MessageKey.SEARCH_FAILED
}
