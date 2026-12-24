package com.github.korurg.feature.title.ui

import com.github.korurg.shared.i18n.MessageKey

/** Maps why a series row cannot start to the short message shown in the row. */
fun EpisodePlayBlock.toMessageKey(): MessageKey = when (this) {
    EpisodePlayBlock.LOADING -> MessageKey.EPISODE_PLAY_LOADING
    EpisodePlayBlock.SEARCH_FAILED -> MessageKey.EPISODE_PLAY_SEARCH_FAILED
    EpisodePlayBlock.SEASON_FILTERED -> MessageKey.EPISODE_PLAY_SEASON_FILTERED
    EpisodePlayBlock.NO_RELEASE -> MessageKey.EPISODE_PLAY_NO_RELEASE
    EpisodePlayBlock.NO_EPISODE -> MessageKey.EPISODE_PLAY_NO_EPISODE
}
